/*
 * Copyright (C) 2026 YorokobiMaster
 * SPDX-License-Identifier: Apache-2.0
 */
package me.sandai.pinlayout;

import static android.hardware.biometrics.BiometricConstants.BIOMETRIC_LOCKOUT_NONE;
import static android.os.UserHandle.USER_CURRENT;

import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.om.OverlayInfo;
import android.content.om.OverlayManager;
import android.hardware.biometrics.BiometricAuthenticator;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricStateListener;
import android.hardware.biometrics.IBiometricEnabledOnKeyguardCallback;
import android.hardware.biometrics.SensorProperties;
import android.hardware.fingerprint.FingerprintManager;
import android.hardware.fingerprint.FingerprintSensorPropertiesInternal;
import android.hardware.fingerprint.IFingerprintAuthenticatorsRegisteredCallback;
import android.os.UserHandle;
import android.util.Log;
import android.util.SparseArrayMap;
import android.util.SparseBooleanArray;

import com.android.internal.widget.LockPatternUtils;

import java.util.List;

/** Reserve the sensor area according to keyguard eligibility, not HAL listening state. */
final class PinLayoutController extends LockPatternUtils.StrongAuthTracker {
    private static final String TAG = "PinLayoutController";
    private static final String LOW_OVERLAY = "me.sandai.overlay.pinlayout.low";

    private final Context mContext;
    private final FingerprintManager mFingerprint;
    private final SparseBooleanArray mEnabled = new SparseBooleanArray();
    private final SparseArrayMap<Integer, Boolean> mEnrolled = new SparseArrayMap<>();
    private List<FingerprintSensorPropertiesInternal> mSensors;

    PinLayoutController(Context context) {
        super(context);
        mContext = context;
        mFingerprint = context.getSystemService(FingerprintManager.class);
    }

    void start() {
        mFingerprint.addAuthenticatorsRegisteredCallback(
                new IFingerprintAuthenticatorsRegisteredCallback.Stub() {
                    @Override
                    public void onAllAuthenticatorsRegistered(
                            List<FingerprintSensorPropertiesInternal> sensors) {
                        mContext.getMainExecutor().execute(() -> listen(sensors));
                    }
                });
    }

    private void listen(List<FingerprintSensorPropertiesInternal> sensors) {
        mSensors = sensors;
        var main = mContext.getMainExecutor();
        new LockPatternUtils(mContext).registerStrongAuthTracker(this);
        mFingerprint.registerBiometricStateListener(new BiometricStateListener() {
            @Override
            public void onEnrollmentsChanged(int userId, int sensorId, boolean enrolled) {
                main.execute(() -> {
                    mEnrolled.add(userId, sensorId, enrolled);
                    update(userId);
                });
            }

            @Override
            public void onStateChanged(int state) {
                // Temporary lockout is not part of StrongAuth.
                if (state == STATE_IDLE || state == STATE_KEYGUARD_AUTH) {
                    main.execute(() -> update(USER_CURRENT));
                }
            }
        });
        mContext.getSystemService(BiometricManager.class).registerEnabledOnKeyguardCallback(
                new IBiometricEnabledOnKeyguardCallback.Stub() {
                    @Override
                    public void onChanged(boolean enabled, int userId, int modality) {
                        if ((modality & BiometricAuthenticator.TYPE_FINGERPRINT) == 0) return;
                        main.execute(() -> {
                            mEnabled.put(userId, enabled);
                            update(userId);
                        });
                    }
                });
        mFingerprint.addLockoutResetCallback(new FingerprintManager.LockoutResetCallback() {
            @Override
            public void onLockoutReset(int sensorId) {
                update(USER_CURRENT);
            }
        });
        mContext.registerReceiverForAllUsers(new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                update(USER_CURRENT);
            }
        }, new IntentFilter(DevicePolicyManager.ACTION_DEVICE_POLICY_MANAGER_STATE_CHANGED),
                null, null);
    }

    @Override
    public void onStrongAuthRequiredChanged(int userId) {
        update(userId);
    }

    @Override
    public void onIsNonStrongBiometricAllowedChanged(int userId) {
        update(userId);
    }

    private boolean canUseUdfps(int userId) {
        if (!mEnabled.get(userId)) return false;
        for (var sensor : mSensors) {
            if (!mEnrolled.getOrDefault(userId, sensor.sensorId, false)) continue;
            if (!sensor.isAnyUdfpsType()) continue;
            boolean strong = sensor.sensorStrength == SensorProperties.STRENGTH_STRONG;
            if (!isBiometricAllowedForUser(strong, userId)) continue;

            int disabled = mContext.getSystemService(DevicePolicyManager.class)
                    .getKeyguardDisabledFeatures(null, userId);
            if ((disabled & DevicePolicyManager.KEYGUARD_DISABLE_FINGERPRINT) != 0) return false;
            int lockout = mFingerprint.getLockoutModeForUser(sensor.sensorId, userId);
            if (lockout == BIOMETRIC_LOCKOUT_NONE) return true;
        }
        return false;
    }

    private void update(int changedUser) {
        int userId = ActivityManager.getCurrentUser();
        if (changedUser != USER_CURRENT && changedUser != userId) return;
        UserHandle user = UserHandle.of(userId);
        OverlayManager overlays = mContext.getSystemService(OverlayManager.class);
        OverlayInfo info = overlays.getOverlayInfo(LOW_OVERLAY, user);
        if (info == null) {
            Log.e(TAG, "Missing PIN overlay for user " + userId);
            return;
        }
        boolean low = !canUseUdfps(userId);
        if (info.state == (low ? OverlayInfo.STATE_ENABLED : OverlayInfo.STATE_DISABLED)) return;
        try {
            overlays.setEnabled(LOW_OVERLAY, low, user);
        } catch (IllegalStateException | SecurityException e) {
            Log.e(TAG, "Cannot set PIN overlay for user " + userId, e);
        }
    }
}

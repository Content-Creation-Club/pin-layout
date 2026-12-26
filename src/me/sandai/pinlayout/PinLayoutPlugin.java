/*
 * Copyright (C) 2026 YorokobiMaster
 * SPDX-License-Identifier: Apache-2.0
 */
package me.sandai.pinlayout;

import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.os.PatternMatcher;
import android.os.UserHandle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import com.android.systemui.plugins.OverlayPlugin;
import com.android.systemui.plugins.annotations.Requires;

/** Apply the current user's RRO to an already inflated PIN without recreating its input. */
@Requires(target = OverlayPlugin.class, version = OverlayPlugin.VERSION)
public final class PinLayoutPlugin implements OverlayPlugin {
    private static final String SYSTEMUI = "com.android.systemui";
    private Context mHostContext;
    private View mBouncer;
    private int mIconId;
    private int mIconSize;
    private int mBottomMargin;

    private final ViewTreeObserver.OnGlobalLayoutListener mLayoutListener = this::applyGeometry;
    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            readGeometry();
        }
    };

    @Override
    public void onCreate(Context sysuiContext, Context pluginContext) {
        mHostContext = sysuiContext;
    }

    @Override
    public void setup(View statusBar, View navBar) {
        // CentralSurfaces posts setup separately from plugin connection and teardown.
        if (mHostContext == null) return;
        mBouncer = statusBar.findViewById(statusBar.getResources().getIdentifier(
                "keyguard_bouncer_container", "id", SYSTEMUI));
        mBouncer.getViewTreeObserver().addOnGlobalLayoutListener(mLayoutListener);

        IntentFilter overlays = new IntentFilter(Intent.ACTION_OVERLAY_CHANGED);
        overlays.addDataScheme("package");
        overlays.addDataSchemeSpecificPart(SYSTEMUI, PatternMatcher.PATTERN_LITERAL);
        mHostContext.registerReceiverForAllUsers(mReceiver, overlays, null, null);
        mHostContext.registerReceiverForAllUsers(mReceiver,
                new IntentFilter(Intent.ACTION_USER_SWITCHED), null, null);
        readGeometry();
    }

    @Override
    public void onDestroy() {
        if (mBouncer != null) {
            mBouncer.getViewTreeObserver().removeOnGlobalLayoutListener(mLayoutListener);
            mHostContext.unregisterReceiver(mReceiver);
        }
        mHostContext = null;
    }

    private void readGeometry() {
        try {
            // The shade's window resources can still reflect the previous overlay.
            Resources res = mHostContext.createContextAsUser(
                    UserHandle.of(ActivityManager.getCurrentUser()), 0)
                    .getPackageManager().getResourcesForApplication(SYSTEMUI);
            mIconId = res.getIdentifier("pin_udfps_icon", "id", SYSTEMUI);
            mIconSize = res.getDimensionPixelSize(
                    res.getIdentifier("pin_udfps_icon_size", "dimen", SYSTEMUI));
            mBottomMargin = res.getDimensionPixelSize(
                    res.getIdentifier("pin_udfps_bottom_margin", "dimen", SYSTEMUI));
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException e) {
            mIconId = View.NO_ID;
            Log.e("PinLayoutPlugin", "Cannot read PIN geometry", e);
            return;
        }
        applyGeometry();
    }

    private void applyGeometry() {
        if (mBouncer.getVisibility() != View.VISIBLE) return;
        View icon = mBouncer.findViewById(mIconId);
        if (icon == null) return;

        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) icon.getLayoutParams();
        if (params.width == mIconSize && params.height == mIconSize
                && params.bottomMargin == mBottomMargin) return;
        params.width = mIconSize;
        params.height = mIconSize;
        params.bottomMargin = mBottomMargin;
        icon.setLayoutParams(params);
    }
}

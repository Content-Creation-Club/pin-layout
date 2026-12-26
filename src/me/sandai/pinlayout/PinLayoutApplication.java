/*
 * Copyright (C) 2026 YorokobiMaster
 * SPDX-License-Identifier: Apache-2.0
 */
package me.sandai.pinlayout;

import android.app.Application;

public final class PinLayoutApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        new PinLayoutController(this).start();
    }
}

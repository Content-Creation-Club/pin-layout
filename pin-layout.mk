# Copyright (C) 2026 YorokobiMaster
# SPDX-License-Identifier: Apache-2.0

PRODUCT_PACKAGES += \
    PinLayout \
    PinLayoutLowOverlay \
    privapp-permissions-pin-layout

# SystemUI must own the portrait layout and marker IDs before the LOW RRO can target it.
DEVICE_PACKAGE_OVERLAYS += $(LOCAL_PATH)/overlay
PRODUCT_ENFORCE_RRO_EXCLUDED_OVERLAYS += $(LOCAL_PATH)/overlay

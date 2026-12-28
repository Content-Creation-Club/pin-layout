# PinLayout

A portrait lock screen PIN layout for Android devices with an under-display fingerprint sensor.

The keypad moves up when fingerprint unlock is available and down when it isn't. Switching layouts preserves any digits you've entered.

## Integration

Place this repository at `hardware/pin-layout` and add the following to your product makefile:

```makefile
$(call inherit-product, hardware/pin-layout/pin-layout.mk)

DEVICE_PACKAGE_OVERLAYS += $(LOCAL_PATH)/overlay/PinLayout
PRODUCT_ENFORCE_RRO_EXCLUDED_OVERLAYS += $(LOCAL_PATH)/overlay/PinLayout
```

Append this entry to SystemUI's existing `config_pluginAllowlist`:

```xml
<item>me.sandai.pinlayout/.PinLayoutPlugin</item>
```

## Device configuration

Set the dimensions in `overlay/PinLayout/frameworks/base/packages/SystemUI/res/values/dimens.xml`.

Example for Xiaomi 15 (`dada`):

```xml
<resources>
    <dimen name="pin_udfps_icon_size">164px</dimen>
    <dimen name="pin_udfps_bottom_margin">357px</dimen>
    <dimen name="pin_udfps_keypad_gap">40dp</dimen>
    <dimen name="pin_eca_bottom_margin">12dp</dimen>
</resources>
```

Use the sensor diameter for the icon size. Measure Y from the top of the screen to the center of the sensor.
On `dada`, 60 dp of bottom padding at 520 dpi equals 195 px.

```text
bottom margin = screen height - bottom padding - Y - sensor radius
              = 2670 - 195 - 2036 - 82 = 357 px
```

Adjust the keypad gap and the emergency call button's bottom margin to taste.

![Xiaomi 15: the PIN keypad moves down 341 px when fingerprint unlock is unavailable.](layout.svg)

## License

[Apache-2.0](LICENSE)

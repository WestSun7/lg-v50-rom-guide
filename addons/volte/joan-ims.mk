# Device makefile fragment for the AP-side IMS stack (Java ImsService).
# Modified 2026-12 for the LG V50 on LineageOS 24; see V50-CHANGES.md.
#
# Drop this repo in at vendor/lge/joan-ims/, then from
# device/lge/joan/device.mk (or joan-common):
#
#     $(call inherit-product, vendor/lge/joan-ims/joan-ims.mk)
#
# LOCAL_PATH here is this file's directory (the repo root).

LOCAL_PATH := $(dir $(lastword $(MAKEFILE_LIST)))

PRODUCT_PACKAGES += \
    JoanFwVolte \
    JoanIms \
    JoanImsPhoneDefault

# The IMS feature flag the framework reads before it will construct
# ImsResolver at all. system_ext, matching the app.
#
# org.joan.ims.xml is deliberately NOT copied here: it is installed by the
# privapp-permissions-org.joan.ims.xml prebuilt_etc in Android.bp, which
# puts it on system_ext alongside the app. Copying it here as well
# installed the same allowlist onto two partitions.
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)permissions/android.hardware.telephony.ims.xml:$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/permissions/android.hardware.telephony.ims.xml

# config_device_volte_available is set by JoanFwVolte, so the device tree
# needs no framework-res overlay for it.

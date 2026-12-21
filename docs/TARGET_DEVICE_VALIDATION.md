# Target Device Validation — Tecno POVA 6 Neo

Test supplied by the device owner on 21 December 2026 using UQBA Game Engine 0.7.0.

## Confirmed device
- Manufacturer/model: TECNO / TECNO LI6
- Android: 15, API 35
- ABI list: arm64-v8a, armeabi-v7a, armeabi
- OpenGL ES: 3.2
- GLES vendor/renderer: ARM / Mali-G57 MC2
- Vulkan hardware feature flag: advertised

## Vulkan loader test — passed
The UQBA native probe executed inside the app process and reported:
- Vulkan instance creation: passed
- Physical devices: 1
- Device: Mali-G57 MC2, integrated GPU
- Vulkan API: 1.1.177
- Device extensions: 69
- VK_KHR_swapchain: advertised
- Graphics queue: available
- Compute queue: available

This confirms Android's system Vulkan loader can create an instance and enumerate the Mali-G57 device for UQBA. It is a meaningful prerequisite for future Vulkan-backed runtime work.

## What this test does not establish
No logical Vulkan device was created. No Android surface, swapchain, rendered frame, shader compilation, memory import, DXVK, Wine, Box64, or Windows executable was tested. The report explicitly says the Windows runtime is not installed.

## Graphics backend decision
Use the stock Android Vulkan driver as the initial baseline. Do not replace it with PanVK simply because PanVK reports a newer Vulkan version. First build the runtime's Android surface/swapchain path against the system driver and run a known rendering test. PanVK can remain an optional later experiment if a real runtime integration mechanism is established and its results outperform or fix a demonstrated system-driver limitation.

Do not select Qualcomm Turnip for this Mali device.

## Current launch status
UQBA has not yet installed an Android Wine/Box64 runtime. The game library can scan and identify EXE files, but it cannot launch them yet. GTA V remains untested by UQBA.

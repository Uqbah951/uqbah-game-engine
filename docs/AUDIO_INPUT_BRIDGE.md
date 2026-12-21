# UQBA v0.9 Android audio and input bridge

This milestone adds native Android-side adapters that can be connected to a Windows
compatibility runtime without replacing UQBA's launcher identity.

## Input

- Keyboard key-down/key-up events are normalized into a bounded, thread-safe queue.
- Gamepad/joystick motion events expose X/Y/Z/RZ axes and device identity.
- Mouse/stylus pointer events are normalized.
- A touch-control surface can submit normalized pointer coordinates through
  `RuntimeInputRouter.offerTouch`.
- Events are observed without consuming them, preserving normal Android and Compose
  interaction.
- Queue capacity is 256 packets; oldest packets are discarded under overload.

## Audio

`RuntimeAudioOutput` provides an Android `AudioTrack` streaming sink for interleaved
signed 16-bit stereo PCM at 48 kHz, with game audio attributes and low-latency mode.
A runtime adapter must convert Wine/Box64 audio output to this PCM format and call
`start`, `write`, `setVolume`, and `close` from its audio worker/lifecycle.

## Current boundary — do not confuse bridge with a running runtime

This is an Android audio sink and input-event transport, not a Wine/Box64 integration.
No Wine/Box64 binaries, Android process launcher, Wine prefix, X/Wayland display
server, DXVK/VKD3D graphics translation, or runtime-to-PCM/input adapter is included.
The existing Play action must remain disabled until those components are ported,
licensed, built for Android ARM64, and exercised on real hardware.

## Next required runtime work

1. Port an Android-targeted Wine build and Box64 Android process integration.
2. Implement isolated prefix/rootfs installation and process supervision.
3. Integrate a display compositor and Mali-capable graphics translation path.
4. Connect Wine audio output to `RuntimeAudioOutput`.
5. Translate `RuntimeInputRouter` packets into the runtime's input protocol.
6. Verify process launch, display, audio, keyboard, touch and gamepad independently
   before enabling Play.

# BlueHands

Minimal Android camera app that tracks up to two hands with MediaPipe and draws a translucent cyan hand overlay over the live camera preview.

## Build
Push to `main` or run **Actions → Android APK → Run workflow**. The workflow downloads the MediaPipe Hand Landmarker model, builds the debug APK, and uploads it as the `BlueHands-debug` artifact.

## Current prototype
- Rear camera preview
- Two-hand landmark tracking
- Cyan translucent palm and broad finger overlay
- Full-screen camera view

## Notes
The current prototype uses the default rear camera. Selecting the phone's ultra-wide physical camera is device/firmware dependent and is a follow-up task. The overlay is an initial 2D silhouette approximation, not a fully rigged 3D hand mesh yet.

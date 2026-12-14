# Rex Agent — Touchless 3D Hand Control for Android

Control any app on your phone without touching the screen using front-camera hand tracking, a 3D floating HUD cursor, and Android Accessibility gestures.

## Gestures
- **Point Index Finger:** Move the 3D cursor anywhere on screen
- **Quick Pinch (Thumb + Index):** Tap at the cursor
- **Pinch + Drag:** Scroll or swipe (TikTok, Reels, feeds)
- **Peace Sign (Hold 0.6s):** Go Back

## How to Build the `.apk` on Your Phone (No PC Needed)
1. Unzip `RexAgent.zip` on your phone (or upload its contents to a new free GitHub repository).
   - Make sure `.github/workflows/build-apk.yml` is included at the root of the repo.
2. Open your GitHub repo in your phone browser and tap the **Actions** tab.
3. Wait ~2–3 minutes for **Build RexAgent APK** to finish (green checkmark).
4. Tap the finished run, scroll down to **Artifacts**, and download **RexAgent-debug-apk**.
5. Unzip and install `app-debug.apk` on your Android phone.

## Permissions to Enable in the App
1. **Camera Access** (front-camera hand tracking)
2. **Display Over Other Apps** (3D cursor HUD overlay)
3. **Accessibility Service** (lets Rex Agent tap and scroll inside other apps)

# FocusGuard

An Android app that helps you quit doomscrolling and porn.

- **Scroll blocker**: the moment you scroll Instagram Reels, YouTube Shorts, Snapchat Spotlight or TikTok, it sends you to the home screen and shows *"Stop watching this brain rot. Focus."* with a motivational quote.
- **Porn blocker**: if adult words or sites (in a browser address bar or any on-screen text) appear, it sends you home and shows an encouraging message and quote.

Everything runs on the phone. No internet permission, nothing is collected.

## Only the apps you pick
On the main screen, tick the apps to watch: social apps for the scroll blocker, browsers for the porn blocker. Common ones are ticked by default.
Android delivers screen events **only from those apps** to FocusGuard, so in every other app it does nothing and uses no battery.
There is no extra background service or notification: Android keeps the accessibility service running by itself and restarts it after a reboot.

## How it works
An Android `AccessibilityService` (`GuardService`) reads the current screen:
- scroll events + the view IDs of short-video players → block (`Detector.isShortVideoFeed`)
- on-screen text, checked at most once a second → block if an adult term matches (`Detector.isAdult`)

Battery: events come only from watched apps, at most 2 per second (`notificationTimeout`). The screen is only read when needed (never for TikTok scrolls), and each read stops at 800 elements.

Edit the lists in `app/src/main/java/com/focusguard/Detector.kt` to add apps, view IDs or words.

## Build and install
Needs Android Studio (or the Android SDK with `ANDROID_HOME` set).

```
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
./gradlew test   # detector unit tests
```

Open FocusGuard → **Open accessibility settings** → FocusGuard → turn it on.
On Android 13+, sideloaded apps may need: App info → ⋮ → *Allow restricted settings* first.

## Limits
- Porn detection is text-based (words and domains); it does not look at images.
- Reels/Shorts are detected by the apps' internal view IDs, which can change when those apps update. If blocking stops, update `SHORTS_VIEW_IDS`.
- You can turn the service off in settings; this is a commitment tool, not a lock.

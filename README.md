# FocusGuard

An Android app that helps you quit doomscrolling and porn.

- **Scroll blocker**: the moment you scroll Instagram Reels, YouTube Shorts, Snapchat Spotlight or TikTok, it sends you to the home screen and shows *"Stop watching this brain rot. Focus."* with a motivational quote.
- **Porn blocker**: if adult words or sites (in a browser address bar or any on-screen text) appear, it sends you home and shows an encouraging message and quote.

The blocker runs entirely on the phone and never sends what's on your screen anywhere. Only the planner is backed up, and only after you sign in with Google.

- **Ticking an app** asks you to confirm first, with a short motivational message.
- **Hard to quit**: unticking an app, opening FocusGuard's App info (Uninstall / Force stop), its Accessibility on/off page, or the uninstall dialog sends you to a pause screen. It shows a quote, asks why you're doing this, then makes you wait 1:30 and type *"I am sure and I will not regret this"*. Only then does it remove the tick, or let you turn FocusGuard off or uninstall it for the next 5 minutes.

- **Uninstall block**: tap *Block uninstalling (device admin)* on the main screen and activate. Android then refuses to uninstall FocusGuard until it is deactivated under Settings → Security → Device admin apps, and that page also goes through the pause screen.

- **Planner**: TODAY has your tasks (unfinished ones carry over) and today's habits to tick, with streaks. MONTH has goals for the month and daily habits with a start and end date. Stored on the phone (`planner.json`) and, after *Sign in with Google* (GUARD tab), backed up to Firebase Firestore so it survives a new phone.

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

## Firebase setup
`app/google-services.json` points at the Firebase project. In the Firebase console:
- Authentication → Sign-in method → **Google** on.
- Firestore → Rules: paste [`firestore.rules`](firestore.rules) and **Publish** (each user can only read and write `users/{their uid}`).
- Project settings → your Android app: add the SHA-1 and SHA-256 of the signing key (`keytool -list -v -keystore release.jks`). Google sign-in only works in builds signed with a registered key.

## Build and install
Needs Android Studio (or the Android SDK with `ANDROID_HOME` set).

```
./gradlew assembleRelease   # needs release.jks + keystore.properties in the project root
adb install app/build/outputs/apk/release/app-release.apk
./gradlew test   # detector unit tests
```

Open FocusGuard → **Open accessibility settings** → FocusGuard → turn it on.
On Android 13+, sideloaded apps may need: App info → ⋮ → *Allow restricted settings* first.

## Limits
- Xiaomi/MIUI and some other phones block apps from opening screens in the background: if the quote screen doesn't show, allow FocusGuard *Display pop-up windows while running in the background* (App info → Other permissions).
- Porn detection is text-based (words and domains); it does not look at images.
- Reels/Shorts are detected by the apps' internal view IDs, which can change when those apps update. If blocking stops, update `SHORTS_VIEW_IDS`.
- The pause screen adds friction, it is not a lock: after the wait you can still turn it off. Safe Mode also turns it off (Device admin apps can then be deactivated there).
- The guard recognises English Settings labels on stock Android, Pixel, Samsung and Xiaomi. On other phones or languages, add the labels or package to `GUARD_PKGS` / `TAMPER_TERMS` in `Detector.kt`.

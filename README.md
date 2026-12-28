# FocusGuard

An Android app that helps you quit doomscrolling and porn.

- **Scroll blocker**: the moment you scroll Instagram Reels, YouTube Shorts, Snapchat Spotlight or TikTok, it sends you to the home screen and shows *"Stop watching this brain rot. Focus."* with a motivational quote.
- **Porn blocker**: if adult words or sites (in a browser address bar or any on-screen text) appear, it sends you home and shows an encouraging message and quote.

Everything runs on the phone: no account, no internet, and nothing on your screen is sent anywhere.

- **Daily time limits**: every app row has a second tick, *+ TIMER* (none set by default). Pick the hours and minutes allowed per day; when they run out the app stays closed until midnight. Works with or without the first tick. Setting or lowering a limit is instant; raising or removing one goes through the 5:00 pause screen.
- **Your own block screen**: add pictures (GIFs move) and your own lines in the *Block screen* card. With none, the screens show quotes. The pictures stay inside the app and are left out of Android's backup.
- **Ticking an app** asks you to confirm first, with a short motivational message.
- **Hard to quit**: unticking an app, opening FocusGuard's App info (Uninstall / Force stop), its Accessibility on/off page, or the uninstall dialog sends you to a pause screen. It shows a quote, asks why you're doing this, then makes you wait (5:00 to untick, 10:00 to turn off or uninstall) and type *"I am sure and I will not regret this"*. Only then does it remove the tick, or let you turn FocusGuard off or uninstall it for the next 5 minutes.

- **Uninstall block**: tap *Block uninstalling (device admin)* on the main screen and activate. Android then refuses to uninstall FocusGuard until it is deactivated under Settings → Security → Device admin apps, and that page also goes through the pause screen.

- **Blocked words**: built-in words (porn sites, Tango, eLive, hot pics…) plus your own. A watched app showing one is closed, and any installed app named after one is blocked. Removing your own words goes through the pause screen.

## Only the apps you pick
On the main screen, tick the apps to watch: social apps for the scroll blocker, browsers for the porn blocker. Common ones are ticked by default.
Android delivers screen events **only from those apps** to FocusGuard, so in every other app it does nothing and uses no battery.
There is no notification. Android keeps the accessibility service running and restarts it after a reboot. Some power modes kill it and leave its switch on; to let FocusGuard switch itself back on (checked when you open it and every 15 minutes), run once from a computer:

```
adb shell pm grant com.focusguard android.permission.WRITE_SECURE_SETTINGS
```

Super power saving still stops it while the mode is on, unless FocusGuard is one of the mode's allowed apps.

## How it works
An Android `AccessibilityService` (`GuardService`) reads the current screen:
- scroll events + the view IDs of short-video players → block (`Detector.isShortVideoFeed`)
- on-screen text, checked at most once a second (and always on a new screen) → block if an adult term matches (`Detector.isAdult`)

Battery: events come only from watched apps, at most 2 per second (`notificationTimeout`). The screen is only read when needed (never for TikTok scrolls), and each read stops at 800 elements.

Edit the lists in `app/src/main/java/com/focusguard/Detector.kt` to add apps, view IDs or words.

## Build and install
Needs Android Studio (or the Android SDK with `ANDROID_HOME` set).

```
./gradlew assembleFullRelease   # needs release.jks + keystore.properties in the project root
adb install app/build/outputs/apk/full/release/app-full-release.apk
./gradlew test   # detector unit tests
```

There are two builds. `full` has everything above. `play` is for Google Play, which bans making an app hard to turn off or uninstall: it leaves out the uninstall lock, the turn-off guard and self-restart. See [play/SUBMIT.md](play/SUBMIT.md).

Open FocusGuard → **Open accessibility settings** → FocusGuard → turn it on.
On Android 13+, sideloaded apps may need: App info → ⋮ → *Allow restricted settings* first.

## Limits
- Time limits count only the app you are using, in 5-second steps, not one playing in a small floating window. The day follows the phone's clock, so changing the date resets the count.
- Xiaomi/MIUI and some other phones block apps from opening screens in the background: if the quote screen doesn't show, allow FocusGuard *Display pop-up windows while running in the background* (App info → Other permissions).
- Porn detection is text-based (words and domains); it does not look at images.
- Reels/Shorts are detected by the apps' internal view IDs, which can change when those apps update. If blocking stops, update `SHORTS_VIEW_IDS`.
- The pause screen adds friction, it is not a lock: after the wait you can still turn it off. Safe Mode also turns it off (Device admin apps can then be deactivated there).
- The guard recognises English Settings labels on stock Android, Pixel, Samsung and Xiaomi. On other phones or languages, add the labels or package to `GUARD_PKGS` / `TAMPER_TERMS` in `Detector.kt`.

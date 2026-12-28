# Putting FocusGuard on Google Play (private test)

An internal test installs from the Play Store and only people you list can get it. It works before the store page is finished. Going public is separate: a new personal account first needs a closed test with 12 testers for 14 days in a row.

## Build
```
./gradlew bundlePlayRelease   # app/build/outputs/bundle/playRelease/app-play-release.aab
```
The `play` build has no uninstall lock, no turn-off guard, no self-restart and no permissions. Raise `versionCode` in `app/build.gradle.kts` before every upload.

## Steps
1. Create a developer account at https://play.google.com/console and finish the identity check.
2. **Create app**: name `FocusGuard`, App, Free.
3. **Testing → Internal testing → Testers**: make an email list with your own Google account.
4. **Create new release**. For app signing, choose to use your own existing key (`release.jks`) if you want Play to update the app already on your phone. With Google's key you must uninstall that one first.
5. Upload the `.aab`, save and roll out.
6. Fill in the declarations Play asks for, with the answers below.
7. Open the tester link on your phone, accept, and install from the Play Store.

## Answers

**Privacy policy URL**: https://github.com/itssayushhere/focusguard/blob/main/app/src/main/res/raw/privacy.txt (works once this is on `main`)

**Accessibility declaration**
- Is it an accessibility tool for people with disabilities? **No.**
- What it is used for:
  > FocusGuard helps people stop compulsive scrolling and viewing adult content. In apps the user ticks, it uses the AccessibilityService API to detect endless short-video feeds (by view IDs) and adult text on screen, then goes back and shows a full-screen reminder. In apps where the user sets a daily time limit, it detects which app is in the foreground and counts the time. Android has no other API that can tell a short-video feed from the rest of an app. Screen content is processed in memory on the device and is never stored or transmitted; the app has no internet permission. The user sees an in-app disclosure and must agree before being sent to the accessibility settings. The app does not prevent or obstruct being disabled or uninstalled.
- If a video is asked for, record: opening the app, *Turn on protection*, the consent screen, *I agree*, switching it on, a Reel being closed.

**Data safety**: no data collected, no data shared.
**Ads**: none. **Target audience**: 18 and over.

**Short description**
> Blocks Reels, Shorts and adult content, and sets daily limits for your apps.

**Full description**
> FocusGuard helps you take your time back.
>
> • Closes endless short-video feeds the moment you start scrolling
> • Closes adult content in the apps and browsers you pick
> • Daily time limits for any app
> • Your own blocked words, pictures and reminders
> • A 5-minute pause before you can loosen your own rules in the app
>
> FocusGuard uses the AccessibilityService API to see which app is open and to read the screen in the apps you pick. Everything is checked on your phone. It has no internet permission, no account and no ads.

## Not made yet
A public store page also needs a 512×512 icon, a 1024×500 banner and at least 2 phone screenshots.

# Scrollmeter (Android)

Counts Instagram Reels and YouTube Shorts as you scroll.

## Features
- Live floating counter that changes colour and mood as your count climbs
- Per-app split (Instagram / YouTube) and a rough time estimate
- Daily limit with a cover screen, plus one "5 more" per day after a 10 s wait
- Streak of days under your limit, 7-day bar chart, share button
- Funny milestone messages at 25, 50, 75, 100, 150, 200 reels

## Get the APK without Android Studio (GitHub Actions)
1. Create a free GitHub account and a new empty repository.
2. Upload everything in this folder (keep the `.github` folder).
3. Open the repository's Actions tab, run "Build APK" (it also runs on every upload).
4. When it finishes, open the run and download the artifact "Scrollmeter-debug-apk".
5. Unzip it, copy the .apk to your phone, tap it, and allow "Install unknown apps".

## Or build with Android Studio
Open this folder, let Gradle sync, press Run with your phone connected (USB debugging on).

## Use
1. Open the app and tap "Enable counting", then turn the service on.
2. Open Instagram Reels or YouTube Shorts. A counter pill appears at the top right.

## Notes
- Detection uses Android's Accessibility Service and the apps' internal view IDs, so counts are estimates and may break after Instagram or YouTube updates.
- Rename the app in `app/src/main/res/values/strings.xml`.
- No internet permission; all data stays on the phone.

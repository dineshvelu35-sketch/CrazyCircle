# CrazyCircle - Truth or Dare

Offline party game for Android. No login, no internet, no ads. English, Tamil, Telugu and Hindi.

- 15 modes: Classic, Funny, Kids, Family, Teen, College, Hostel, Friends, Couples (18+, age check), Party, Crazy, Office, Mystery, Travel, Custom
- Easy, Medium and Challenging levels
- Spinning wheel, flick-to-spin bottle, mystery box, Rapid Fire, 12 wild cards, Surprise me, mini-games
- 5,000 truths, 5,000 dares, 2,000 funny challenges, 2,000 mini-games, 3,650 daily challenges (see docs/CONTENT_REPORT.md)
- Daily challenge (same for everyone that day) with an optional evening reminder, timer, achievements, streaks, favourites, history, your own challenges, skip and save/resume
- Share any card as a picture or text (WhatsApp first), Refer a friend, Explore more apps

## Build
`./gradlew assembleDebug`. CI (.github/workflows/android.yml) runs the content checks, unit tests, builds the APK, walks every
feature on an offline emulator and publishes the APK, screenshots and logs to the `builds` branch.

## Content
Hand-written pools in `tools/content/p_*.py` (all four languages) are combined by `tools/content/build_content.py` into
`app/src/main/assets/content`. UI strings live in `tools/strings.py`. Re-run both after editing.
Tamil, Telugu and Hindi text needs a read-through by native speakers before a Play release.

## Fonts
Archivo Black and Fira Sans (SIL Open Font License, see assets/licenses), trimmed to Latin; Indian scripts use the phone's fonts.

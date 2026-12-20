# Close All

One tap clears every app from your Android Recents screen.

Android doesn't let an ordinary app close other apps, so Close All does what you'd
do by hand: it opens Recents and taps its "Clear all" (or "Close all") button.
It needs Android's accessibility switch to do that. No ads, no internet access,
nothing saved or sent anywhere.

## Build it (Windows, one time)

1. Install the latest Android Studio from developer.android.com/studio. In
   Tools > SDK Manager > SDK Platforms, tick Android 17.0 ("CinnamonBun"),
   API level 37.1, and click Apply. The project builds for that level.
2. Unzip this folder, then in Android Studio choose File > Open and pick the
   `CloseAllApps` folder. Wait for it to finish syncing. If it offers to update
   the Android Gradle plugin or Gradle to a newer patch, you can say yes.
3. Choose Build > Build App Bundle(s) / APK(s) > Build APK(s). When it finishes,
   click "locate". The file is `app\build\outputs\apk\debug\app-debug.apk`.
   (Or plug in your phone with USB debugging on and press the green Run button,
   which installs it straight onto the phone and skips step 4 below.)

## Put it on your phone

4. Copy `app-debug.apk` to the phone (USB, Google Drive, or email it to yourself)
   and open it. Android will ask you to allow installs from that app (Files,
   Drive or Chrome). Allow it, install, and you can turn that permission off again
   afterwards. Play Protect may warn that it doesn't recognise the app; choose
   "Install anyway". That warning appears for any app that isn't from the Play Store.

## Switch it on (one time)

5. Tap the new Close All icon. A setup screen opens.
6. Tap "1. Open Accessibility settings", find Close All (often under "Installed
   apps" or "Downloaded apps"), switch it on and confirm.
7. If the switch is greyed out (Android 13 and later do this for apps installed
   from a file): go back, tap "2. Open this app's info page", tap the three-dot
   menu at the top right, tap "Allow restricted settings", then do step 6 again.

From then on, tapping the Close All icon clears your recent apps. While it works,
a calm green tick covers the screen so you don't see the apps slide past. It's a
cover, not true background work: Recents still has to open underneath it.

Optional: pull down Quick Settings, tap the pencil (edit) icon and drag the
"Close all apps" tile in, for a one-tap button from the shade.

## What the accessibility switch allows

Android shows a strong warning when you turn it on, because this switch lets an
app see what's on screen and tap for you. Close All only looks at the screen
right after you tap its icon or tile, only to find the Clear all button. It has
no internet permission, so it couldn't send anything even if it wanted to. You
can turn it off any time in the same Accessibility settings page.

## Limits

- It can only press the button your phone already has. Phones that name or place
  it unusually may not be recognised; then Recents stays open and a short message
  says so, so you can tap Clear all yourself. The wording it looks for is in
  `ClearAllService.kt` (`BUTTON_WORDS`) if you want to add yours.
- Apps you've locked or pinned in Recents (Samsung, Xiaomi, OnePlus allow this)
  stay open, same as when you press Clear all yourself.
- Clearing Recents removes apps from the list and usually stops them, but apps
  that run a background service (music, navigation) may keep going.
- It won't work on the lock screen, and some phone makers turn accessibility
  apps off after a while to save battery. If it stops working, check the switch.
- Android sometimes reminds you that an accessibility app is on. That's normal.
- Clearing all apps doesn't save battery on modern Android; reopening apps from
  scratch uses a bit more. It's handy for privacy and tidiness.

## Disclaimer

Close All is a free personal project, provided as is, with no warranty of any
kind. You install and use it at your own risk. The author isn't responsible for
any lost data, unsaved work or problems with your device that come from using it.
Save your work before you tap: clearing an app can discard anything it hasn't
saved.

This project isn't affiliated with or endorsed by Google, Android or any phone
maker. Android is a trademark of Google LLC.

## License

Released under the [MIT License](LICENSE).

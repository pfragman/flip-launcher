# Device Testing (Espresso)

`ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest` installs the debug build, a separate app from the real launcher, and runs `app/src/androidTest/` on the emulator. Never run it against a real phone.

## When to add a test

- Behavior only a real screen has: focus, key presses, moving between pages, popups, what Android itself answers
- Not for rules and parsing: those belong in the unit tests (`app/src/test/`)

Each one costs more than a unit test and fails less precisely.

## How

- Press keys with `LauncherUiTestHelper.pressDpad`, so they travel the same path as the phone's own keys
- Notification updates arrive late, so wrap the first check after one in `LauncherUiTestHelper.waitForCheck`. Do not wait with a fixed sleep when there is something to check
- Home stays added behind other pages, so check `isDisplayed`, never that one of its views exists
- Tests may run in any order: put back the settings a test changes

## The emulator

- It needs a 480x854 screen and Android 10
- Its own launcher must stay the home app. With the debug app as home, or the chooser open, no window has focus and the tests stall
- Known failures: `QuickTogglesUiTest.soundTile_centerMovesFromRingToVibrate` (no Do not disturb access) and, at times, `HotspotInstrumentedTest`, which passes again after `adb reboot`

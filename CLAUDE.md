# Working on flip-launcher

Android launcher for a flip phone: Kotlin, XML views, one Fragment per page, SharedPreferences. No Compose, no
ViewModel, no dependency injection. See README.md for the folders and the build commands.

## Rules
- Every feature must work with the D-pad and keypad alone. Check focus: where it starts, where each arrow goes, where it is after Back.
- The target phone has 1 GB RAM. No polling while nothing changes, no slow reads on the main thread, no big libraries.
- Public Android APIs only. `Hotspot` is the one agreed exception. Nothing may be written for one phone model.
- No internet permission. Never log notification text, contacts or file names.
- The look is grey 90s windows with plain readable text. No extra pixelation. Popups use `ListWindow` or the `Theme.Fliplauncher.Window` style.
- The two keys below the screen are called "modifier keys" in text, code and docs. Saved preference names (`soft_key_*`) stay as they are.
- The `setup_*` and `tour_*` texts are the owner's own words. Do not reword them.
- User-visible text goes in `strings.xml`, colors and drawables that belong to the look go through a theme slot.

## Code
- Keep rules that need no Android (`KeyMappings`, `FavoriteSlots`, `WrapAround`) in plain Kotlin objects with unit tests.
- Pages talk to the activity only through `LauncherHost`.
- Comments say why, not what.

## Checking
- Always: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin`
- Behavior on screen: `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest`. Never run it against a real phone.
- Bridge updates arrive late, so wrap the first check after one in `LauncherUiTestHelper.waitForCheck`.
- Known emulator failures: `QuickTogglesUiTest.soundTile_centerMovesFromRingToVibrate` (no Do not disturb access) and, at times, `HotspotInstrumentedTest`.

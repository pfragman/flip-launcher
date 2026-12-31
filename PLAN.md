# FlipLauncher Implementation Plan

The checklist is kept up to date. Sections 1 to 8 are the plan from the start of the project; where they differ from the code, the code is right.

## Current Sprint TODO (Live Checklist)
- [x] Step 1 scaffold: launcher shell with 5-page structure
- [x] Fix first-run white/blank screen risk with explicit background
- [x] Add reusable D-pad focus selectors and focusable row styles
- [x] Implement Right page App Drawer with launchable app list
- [x] Verify D-pad behavior in emulator (UP/DOWN/LEFT/RIGHT/BACK)
- [x] Add first automated tests (page routing and back-to-main)
- [x] Implement Favorites page based on App Drawer components
- [x] Implement Quick Toggles page (ringer, Bluetooth, connectivity panel)
- [x] Implement Main page live notification + media summary cards
- [x] Implement Settings basics (app drawer mode + wallpaper interval)
- [x] Wallpaper image/folder picker with in-launcher rotation (no background work, no system wallpaper change)
- [x] Home: empty screen, bottom notification count bar + popup, center key opens 1-9 favorites grid
- [x] Home clock (on/off, size, 12/24h, date, built-in font families or a picked .ttf/.otf) with Settings preview
- [x] Settings split into sub-menus (Display, Clock, Wallpaper, Notifications); Back closes a sub-menu first
- [x] Wallpaper options: interval incl. each home visit, shuffle, next picture now, fit, dim, phone-shaped preview
- [x] Notification popup: center fires the notification's own tap action, Clear all row; letter rail reacts to pointer hover
- [x] Folder choice: Android's picker grants a storage (keypad pickers can only grant a whole one), a D-pad folder browser in the launcher picks the folder inside it
- [x] Stock-launcher look: app list over the dimmed wallpaper with a letter rail that shows only letters in use (keys 2-9 jump by letter), favorites as an icon grid (3x4 by default like the keypad 1-9 * 0 #, size set in Settings, fixed slots, every cell reachable with the D-pad, center on an empty cell picks an app for it), wallpaper visible on every page under a dark scrim, translucent focus tiles, shadowed clock, gray stock-style modifier key bar on every page except home (left = View options popup; favorites right = Edit mode: center replace/add/remove via the app list, left Move/Place swaps, right Done; app list has no favorite stars; smaller grids drop favorites that no longer fit when the View popup closes; popups show Close); favorites options (columns 2-4, rows 2-6, icons only or with names, key numbers off by default); modifier keys and center key remappable in Settings > Keys (defaults F1/F2, also standard SOFT_LEFT/RIGHT and MENU); edge to edge like the stock home (wallpaper behind the status bar, the phone's own key bar hidden)
- [x] Quick settings page like a pulled-down shade, public APIs only (2026-12-10): round icon-only tiles in a 3x2 grid (Wi-Fi, Bluetooth, Hotspot / Sound, Do not disturb, Timer), the icon and fill show the state; center or keys 1-6 press, holding center opens the tile's settings (QuickTileView: hold delay or the key's long-press repeat). Bluetooth, Sound (Normal/Vibrate/Silent) and Do not disturb switch directly; Hotspot switches directly too once "Modify system settings" is allowed (`Hotspot`, 2026-12-26), and falls back to the phone's hotspot page, which is also its hold action. Wi-Fi opens the phone's page with the switch on top because Android 10 blocks apps targeting it from switching it (hold: Wireless/Network). Timer picker (Up/Down 1 min, Left/Right to multiples of 5, number keys, center or right modifier key Start) hands off to the Clock app; hold opens the Clock's Countdown Timer list (the Kyocera Clock ignores SHOW_TIMERS). Notifications moved here from home (list under the tiles, Clear all last); home keeps only the clock, call and media cards. Paired-device list dropped: connecting needs hidden APIs and the paired list page is not exported
- [x] Settings > Keys, phase 1 (2026-12-26): lists the phone's own keys (asked from Android's input devices, no phone model in the code), "Press a button" jumps to one, each key has a Tap and a Hold action on home (built-in, nothing, app, launcher page, call someone) and a name from a list. Hold leaves a digit's dialing alone. The last key that opens Settings can't be taken away. A key the phone answers itself is noticed when another screen comes up during a test; its line then leads to the phone's own key settings screen, found by its name
- [x] Keys, menus and wording (2026-12-26): Back goes one step back in every key menu, also from the app list; the left modifier key renames the focused button (typed or from a list); the two keys below the screen are called "modifier keys" everywhere, under their own heading
- [x] Settings > Keep alive (2026-12-26, reworked 2026-12-27): keeps the apps on a list from being ended first and starts them again when they die, right away or with a least gap of 5/15/30/60 min; an app that keeps dying waits longer each time (`KeepAlivePolicy`), one the user closed does not. While the list has an app, the notification listener is a foreground service, and `AppWatch` holds a connection to one of the app's standard services that lends it that priority. This matters: some phones (MediaTek) bar an app that dies with a low priority until it is opened. Never start a barred app through its data provider: the first version did, the phone then swallowed the app's alarms and stayed awake until a restart (100% to 10% in one night). A barred app gets a "was stopped" notice instead. Still open: an unplugged night on the phone
- [x] First-start setup (2026-12-26): `SetupFragment` stands in for home until it is finished and starts by itself on a fresh install only. Middle key, left and right modifier key (any free key), a map of home whose keys open the real pages with one tip each (`TourTips`), home screen and notification access, about, cheat sheet. Back goes one screen back, a restart goes on from the same screen (`SetupStore`, not backed up). Settings > Setup > Show me around shows it again. Replaces the button check. The jokes (answers to wrong keys, misclick 69, the 60 second wait, which outlasts closing the phone, the goodbye by time of day) are in `SetupJokes`; the IP address in one of them is only shown, the launcher has no internet permission. The Motivation screen gets a button to the GitHub page once there is one
- [x] The launcher's own timer (2026-12-26): `LauncherTimer` replaces the hand-off to the Clock app, which other apps cannot read, pause or cancel. One timer at a time, shown under the controls with the time left, Pause and Cancel; Android's exact alarm wakes the phone, `TimerRingService` rings the phone's alarm sound for up to 2 minutes and `TimerAlertActivity` shows "Time's up" until any key is pressed. Kept over a restart. Holding the Timer button still opens the Clock's timers
- [x] Several icon pack files (2026-12-26): each .zip is a pack of its own (`CustomIconPacks`), the same file name replaces the old one, Settings > Icons > Your packs adds, uses and removes them
- [x] Repo review (2026-12-26): Home always leads home; an invitation is no longer taken for a call and Back does nothing to calls (the end key does); the app list follows installs and has Options (Change icon, App info, Uninstall); home listens to players instead of asking every second; backups leave out people and numbers; debug builds are an app of their own; checks run on GitHub
- [x] Hide apps (2026-12-31): Options > Hide takes an app out of the app list, also while picking one for a favorite or a key (`HiddenApps`). Favorites and keys that already open it keep working. View > Hidden apps lists them, Center shows one again
- [ ] Keys, phase 2: launcher entries the phone's own key settings can pick (keys I-III on the Kyocera), so those keys reach launcher actions from any app
- [ ] Keys, phase 3: more actions (timer, sound mode, app shortcuts), reset per key

## 1) Product Goal
Build a secure, minimalist Android launcher for flip phones with D-pad-first navigation and a 5-page layout.

Primary target device:
- Kyocera DIGNO Keitai 4 (A202KC, A203KC)
- Android 10 (custom ROM family)
- 1 GB RAM, 8 GB storage
- Main display: 3.4 in, 480x854 (portrait)
- Physical D-pad and hardware keys as primary input

## 2) Non-Negotiable Engineering Rules

### Security rules
- Ask only for permissions that are required for a feature.
- Request permissions at runtime only when a user action needs them.
- Do not log private notification content, package names, media titles, or file paths in release builds.
- Keep all app data local; no remote servers and no analytics SDKs.
- Validate all file/folder selections before use (exists, readable, image-only filtering).
- Fail safely: if permission is denied, show a clear message and keep launcher stable.
- Avoid reflection and hidden APIs. One exception the user asked for (2026-12-26): `Hotspot` calls Android's own tethering API, which is not brand-specific.
- Block all APIs introduced after Android 10 unless behind strict version checks.

### Code quality rules
- Small functions: target 8-25 lines, one responsibility each.
- Clear naming: verbs for actions, nouns for models.
- Keep classes focused and short.
- Prefer immutable data models.
- Avoid deep nesting and long condition chains.
- Keep comments short and useful; explain "why", not "what".

### UX rules for flip phone form factor
- D-pad navigation is first-class; touch is optional and not required for core flows.
- High-contrast focus states for every selectable element.
- Large readable text for 480x854.
- No heavy animations.

## 3) Platform and Compatibility
- minSdk: 27 (Android 8.1)
- target behavior: Android 10 (API 29)
- Never assume API 30+ behavior.
- Check API level before any OS-sensitive calls:
  - `if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { ... }`

## 4) Architecture (Simple and Readable)
- `MainActivity`: page host and key routing.
- One Fragment per page:
  - `MainPageFragment`
  - `AppDrawerFragment` (right)
  - `QuickTogglesFragment` (left)
  - `FavoritesFragment` (down)
  - `SettingsFragment` (up)
- Keep business logic outside Fragment UI code:
  - `AppRepository`
  - `FavoritesRepository`
  - `SettingsRepository`
  - `WallpaperController` and `WallpaperRotator`
  - `NotificationBridge`
- State: `SharedPreferences`, read when a page opens. No `ViewModel`, no background jobs.

## 5) Step-by-Step Build Plan

### Step 1: Bootstrap launcher shell
- Create project with Kotlin and XML layouts.
- Configure launcher/home intent filters in manifest.
- Create `MainActivity` and empty 5-page container system.
- Add constants and sealed classes for page directions.

Definition of done:
- App installs, opens, and can be selected as default launcher.

### Step 2: D-pad navigation engine
- Implement key dispatch for UP, DOWN, LEFT, RIGHT, CENTER, BACK.
- Move between pages with directional keys.
- BACK always returns to Main page from sub-pages.
- Add reusable focus helper utilities.

Definition of done:
- Full page switching works without touch input.

### Step 3: Base UI and focus visuals
- Add high-contrast focus selectors in XML drawables.
- Apply `focusable` and `focusableInTouchMode` correctly to all interactive rows.
- Build typography scale for low-resolution readability.

Definition of done:
- Focus is always visible and predictable with D-pad.

### Step 4: Right page app drawer
- Query launchable apps via `PackageManager`.
- Sort A-Z with locale-safe comparator.
- Show in `RecyclerView` with efficient adapter.
- Launch selected app on CENTER key.

Definition of done:
- User can open any launchable app from right page.

### Step 5: Down page favorites
- Implement favorites storage as package-name list.
- Add add/remove favorite actions.
- Reuse app launching and focus behavior from app drawer.

Definition of done:
- Favorites persist across restarts and launch correctly.

### Step 6: Left page quick toggles
- Silent/vibrate/normal cycle via `AudioManager`.
- Bluetooth toggle via supported APIs and state checks.
- Wi-Fi/hotspot action opens connectivity panel intent on Android 10.

Definition of done:
- Toggles work or fail gracefully with clear user feedback.

### Step 7: Main page live cards
- Add notification summary card using `NotificationListenerService`.
- Add media card via `MediaSessionManager`.
- Build explicit empty/error states when access is not granted.

Definition of done:
- Notifications/media appear when permission is enabled.

### Step 8: Up page settings
- Font setting with safe fallback (default font if load fails).
- App drawer mode: icons vs text-only.
- Wallpaper folder picker and interval setting.

Definition of done:
- Settings apply immediately and persist.

### Step 9: Wallpaper rotation (safe and light)
- Change the picture when home is shown or hidden and the interval is over; nothing runs in the background.
- Validate folder and image files before decode.
- Use sampled bitmap decode to reduce memory pressure.
- Catch and surface errors without crashing.

Definition of done:
- Wallpaper rotates reliably without OOM on low RAM.

### Step 10: Hardening pass (security + stability)
- Remove debug logs containing sensitive content.
- Add centralized error handling and user-safe messages.
- Add null safety and lifecycle safety checks.
- Verify no unnecessary permissions remain in manifest.

Definition of done:
- App is stable under denied permissions and bad input paths.

### Step 11: Performance pass for A202KC
- Keep cold start fast (defer heavy work).
- Avoid bitmap churn and object allocations in scroll paths.
- Cache app list where safe.
- Keep background tasks minimal and batched.

Definition of done:
- Smooth navigation on 1 GB RAM target profile.

### Step 12: Test plan (emulator then real phone)
- Emulator profile: 480x854, 1 GB RAM, API 29.
- Test every key flow with D-pad only.
- Test permission denied and revoked flows.
- Test launcher as default after reboot.
- Test wallpaper rotation over several days.

Definition of done:
- All critical flows pass on emulator and A202KC.

## 6) Manifest and Permission Checklist
- Home launcher intent filters
- Notification listener service declaration
- Bluetooth permissions based on API level
- Audio settings access where required
- No unused dangerous permissions

## 7) Coding Style Checklist (enforced during implementation)
- One file, one clear purpose.
- Functions are short and composable.
- No giant adapters or giant fragments.
- Reusable utility functions for key handling and focus movement.
- Unit-test pure logic helpers where possible.

## 8) Milestones
- M1: Launcher shell + 5-page navigation
- M2: App drawer + favorites
- M3: Quick toggles + stable back behavior
- M4: Notifications + media cards
- M5: Settings + wallpaper rotation
- M6: Security hardening + performance tuning

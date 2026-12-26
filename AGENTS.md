# Project Agent Guide

## Repository Context

- flip-launcher is an Android home screen for flip phones, built for the D-pad and the keypad instead of a touch screen
- Kotlin, XML views, one Fragment per page, SharedPreferences. No Compose, no ViewModel, no dependency injection
- The app is in `app/src/main/java/com/pfragman/fliplauncher/`; [README.md](README.md) lists the folders and the build commands
- `framework-stubs/` holds the shape of one Android class that the SDK leaves out, for the hotspot switch
- [PLAN.md](PLAN.md) lists what is done and what is next. Sections 1 to 8 are the plan from the start of the project and can be out of date

## Working Model

- Lead with the answer. Use short complete sentences. No preamble, no "great question."
- If the request is complex, first restate it concisely in your own words so the prompter can check the understanding. If anything is unclear, ask before proceeding.
- Treat clarification questions as requests for explanation. Edit files only when the user asks for changes.
- Say plainly when you disagree with an idea of the user's, including something they wrote or decided earlier, think a result is weaker than they believe, or see a better option, and give the reason. Unearned agreement costs rework later.
- Follow the task's explicit constraints. More specific package or pattern guidance takes precedence over general conventions.
- Read the matching rules below and nearby implementation for the work at hand. Do not load every reference.
- For library usage, consult the relevant README sections matching the installed dependency version. For library changes, also inspect public types, the package manifest, and nearby tests.
- Follow local patterns and keep changes focused. Avoid unrelated cleanup or migrations.

## Conventions

- Every feature must work with the D-pad and keypad alone. Check focus: where it starts, where each arrow goes, where it is after Back.
- The target phone has 1 GB RAM. No polling while nothing changes, no slow reads on the main thread, no big libraries.
- Public Android APIs only. `Hotspot` is the one agreed exception. Nothing may be written for one phone model.
- No internet permission. Never log notification text, contacts or file names.
- The look is grey 90s windows with plain readable text. No extra pixelation. Popups use `ListWindow` or the `Theme.Fliplauncher.Window` style.
- The two keys below the screen are called "modifier keys" in text, code and docs. Saved preference names (`soft_key_*`) stay as they are.
- The end key declines and hangs up calls. Back never does.
- The `setup_*` and `tour_*` texts, and the Motivation in the README, are the owner's own words. Do not reword them.
- User-visible text goes in `strings.xml`. Colors and drawables that belong to the look go through a theme slot.
- Keep rules that need no Android (`KeyMappings`, `FavoriteSlots`, `WrapAround`) in plain Kotlin objects with unit tests.
- Pages talk to the activity only through `LauncherHost`.
- Comments say why, not what.
- The Retro icons and the Pixel clock font are generated — do not edit them by hand, change the scripts in `tools/` and run those

| What | Where |
|---|---|
| Which page shows, where keys go | `MainActivity.kt` |
| What pages may ask of the activity | `ui/LauncherHost.kt` |
| Default and changed keys | `keys/KeyMappings.kt`, `keys/HomeKeys.kt` |
| Saved settings | `data/SettingsRepository.kt` |
| Settings sections | `ui/settings/` |
| Look (pictures and colors) | `app/src/main/themes/retro/` |
| Device test helpers | `app/src/androidTest/.../LauncherUiTestHelper.kt` |

## Testing — Red → Green

Every new behavior and every bug fix starts with a failing test. Run it and see it fail for the right reason before writing the fix, then make it pass. The exceptions below are the only ones; anything else gets a test.

### Unit tests

- Test first: new rules and parsing, and every bug fix (the test reproduces the bug)
- Skip only: generated files, and throwaway exploration you have not committed to
- Table-driven tests when there are several input cases
- Never share mutable state between cases

### Device tests

- Test first: a page or popup with logic (key handling, focus, conditional rendering), and every bug fix there
- Prototype first only: pure layout or styling with no logic, or a design you have not committed to yet
- Before adding, changing or running anything in `app/src/androidTest/`, read [.agents/rules/device-testing.md](.agents/rules/device-testing.md)

## Git

- Read-only git commands are allowed
- Commit each finished feature or fix without asking. Do not create or switch branches, push, or otherwise mutate git state unless the user explicitly asks for that specific git action
- Several sessions can work in this folder at once. Check `git status` and `git log` first, and stage only your own files
- Commit messages: one plain sentence in the imperative, capitalized, no area prefix and no trailing period, adding `(#<issue>)` when the work belongs to an issue, e.g. `Leave calls alone when Back is pressed (#12)`

## Pull Requests

- Open a pull request only when the user asks for one
- Title: the commit message format. Put `Resolves #<issue>` in the description when the PR closes an issue.
- Description: `## What changed`, `## Why`, and `## For the reviewer`, including the checks run and anything not yet tried on real hardware
- For UI changes, list under `## For the reviewer` the pages and states that changed, so the reviewer knows where to look. Take screenshots only when asked; never commit them, except the README's in `docs/screenshots/`.
- One request is one pull request

## Validation

- Always: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin`
- Prefer focused checks while working, such as `./gradlew :app:testDebugUnitTest --tests '*KeysTest'`
- After changing what a page shows or how keys move on it, run the device tests on the emulator
- Report checks run and relevant checks skipped

## Workflows

- Maintaining this setup: [.agents/README.md](.agents/README.md)

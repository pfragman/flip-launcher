# Agent Configuration

Root `AGENTS.md` is the entry point. Cursor, Codex, Copilot, and Claude Code (2.1.277 or later) load it automatically.

Files in `rules/` are plain Markdown. No tool loads them on its own: an agent reads a rule only when `AGENTS.md` links to it, so every rule needs a link in `AGENTS.md` with a concrete trigger, such as the paths it covers.

## Maintaining

- Put guidance that applies to every task in `AGENTS.md`. Put guidance for one area of the code in a rule and link it with a concrete trigger, such as the paths it covers.
- Add a rule for a lasting convention or a concrete risk, not for a one-off discussion.
- Do not add a `CLAUDE.md`. While one exists, Claude Code reads it instead of `AGENTS.md`.

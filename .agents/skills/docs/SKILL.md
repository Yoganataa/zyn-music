---
name: docs
description: Use when writing or editing Zyn documentation, README, CHANGELOG, CREDITS, AGENTS.md, or skill files.
---

# Write Zyn docs

## Language and tone

- Code KDoc, comments, logs, and every doc in `docs/`, `README.md`, `CHANGELOG.md`,
  and `.agents/` are English.
- UI strings stay Indonesian in `values/strings.xml` and English in
  `values-en/strings.xml`; add both, including plurals.
- The README is a product page first: previews, install, features, controls. Deep
  technical detail belongs in `docs/` or a skill, not the README. Task-by-task
  instructions belong in `docs/USAGE.md`; symptom-based fixes belong in
  `docs/TROUBLESHOOTING.md`.
- One home per fact. Link to the document that owns a rule instead of copying it.

## Rules

- Other open-source music player names appear only in `CREDITS.md`. Do not put
  them in code, comments, README, AGENTS.md, docs, or skills.
- Do not add project or brand prefixes to folders, files, functions, classes, or
  tests. The Zyn name is product identity: app id, label, strings, launcher,
  user-agent, log tag, persisted keys.
- `CHANGELOG.md` for 0.1.0 uses only `### Added`; no `Changed`, `Fixed`, date,
  or compare links. Release notes are generated from the matching version
  section, so keep the heading `## [0.1.0]`.
- Keep `AGENTS.md` around 100-150 lines: commands, map, non-obvious invariants,
  verification, boundaries. Move a long procedure into `.agents/skills/` and
  leave a one-line pointer.
- When a convention changes, update `AGENTS.md` in the same commit.
- When a command, path, threshold, or measured number changes, update the doc
  that owns it and the skill that repeats it.
- Screenshots live in `website/screenshots/` and are referenced with relative paths
  from the README. They are WebP, 720×1280, and taken in the English UI on the
  target device.
- Remove stale claims. A doc that says "no animated cover" after adding one is a
  bug.

## Skills

One folder per skill under `.agents/skills/<name>/`, with `SKILL.md`:

```yaml
---
name: motion
description: Use when adding, changing, or tuning a transition or animation in Zyn. Keeps the effect on the smallest surface and inside the low-end frame budget.
---
```

- `name` matches the folder; `description` starts with "Use when" and states the
  trigger.
- Target under 150 lines, maximum 500.
- Put long references, fixtures, or scripts in `references/` or `scripts/` next
  to `SKILL.md`; do not duplicate a whole document.

## Before committing

- `bash scripts/audit.sh` reports no brand names outside `CREDITS.md`.
- `bash scripts/check-docs.sh` passes: links, anchors, headings, fence
  languages, and trailing whitespace.
- The changed doc matches the code and the measured numbers.

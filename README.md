# Human Insanity – Character Sheet

An Android app that shows an isekai-style status window and updates its stats as you listen to an audiobook in Audible.

## Install

1. Open **Releases → Latest build** on your phone and download `HumanInsanity.apk`
   (direct link: `https://github.com/Somebodyiusedtoknoww/Human-insanity-character-sheet/releases/latest/download/HumanInsanity.apk`).
2. Install it from a PC with `adb install -r HumanInsanity.apk` (Play Protect blocks browser installs of apps that use notification access).
3. Open the app and tap the line at the bottom to grant **Notification access**.
   If the switch is greyed out ("Restricted setting"), go to **Settings → Apps → Status → ⋮ → Allow restricted settings**, then try again.
4. Start a book in Audible.

Each push to `main` builds a new APK; install it the same way to update.

## Entering stats

While listening, tap **＋ Update stats here**. The sheet switches to edit mode at the current position: every value becomes an underlined field you can type into. Tap **Save** at the bottom. Only changed values are stored, so later entries keep everything else.

Skills are their own records (name, level, category, active/passive, tags such as RARE or Deactivated, prerequisites, description, duration, cooldown). The sheet lists them grouped by category. Tap a skill to see its details; in edit mode, tapping it edits it, and **＋ Add skill** creates one.

**History** lists every entry. Tap one to open it in edit mode (or delete it). Entries are stored on the phone (`timeline.json` in the app's data); reinstalling with `adb install -r` keeps them. **Import** (in History) loads entries from a JSON file on the phone (an array of `{chapter, chapterAt, at, set}`), replacing entries at the same chapter position.

Entries are matched to Audible's chapter list by title, so they switch exactly at the right point even if their `at` (book time) is only an estimate; the estimate is corrected once that chapter has been played.

## Changing the layout

The layout is in `app/src/main/assets/sheet.json` (rebuild to apply):

- `theme`: colours (`#RRGGBB` or `#AARRGGBB`) and `font` (`serif`, `sans`, `mono`).
- `rows`: each row has `cells`, or is `{ "divider": true }`. A row can have any number of cells.
- Cell options: `text` (with `{variables}`), `weight` (relative width, default 1), `align` (`start`/`center`/`end`), `color`, `size`, `bold`,
  or `bar` + `max` for a progress bar (`max` is a number or a variable name).
- Every `{variable}` in the layout becomes editable in edit mode.
- `{ "skills": "active" | "passive" | "class", "title": "..." }` rows show a skill list (the title is hidden when the list is empty).
- `"optional": true` hides a row when all its variables are empty.
- Built-in variables: `{chapter}`, `{time}` (time in chapter), `{bookTime}`, `{book}`.

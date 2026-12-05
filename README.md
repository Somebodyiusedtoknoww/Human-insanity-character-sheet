# Human Insanity – Character Sheet

An Android app that shows an isekai-style status window and updates its stats as you listen to an audiobook in Audible.

## Install

1. Open **Releases → Latest build** on your phone and download `HumanInsanity.apk`
   (direct link: `https://github.com/Somebodyiusedtoknoww/Human-insanity-character-sheet/releases/latest/download/HumanInsanity.apk`).
2. Install it. Allow installs from your browser if Android asks.
3. Open the app and tap the line at the bottom to grant **Notification access**.
   If the switch is greyed out ("Restricted setting"), go to **Settings → Apps → Status → ⋮ → Allow restricted settings**, then try again.
4. Start a book in Audible.

Each push to `main` builds a new APK, and you install it over the old one.

## Editing the sheet

Everything is in `app/src/main/assets/sheet.json`:

- `theme`: colours (`#RRGGBB` or `#AARRGGBB`) and `font` (`serif`, `sans`, `mono`).
- `rows`: each row has `cells`, or is `{ "divider": true }`. A row can have any number of cells.
- Cell options: `text` (with `{variables}`), `weight` (relative width, default 1), `align` (`start`/`center`/`end`), `color`, `size`, `bold`,
  or `bar` + `max` for a progress bar (`max` is a number or a variable name).
- `timeline`: entries apply once you've reached them, in file order, so keep them in listening order. Two ways to give the time:
  - `{ "at": "1:23:45", "set": { ... } }`: time in the whole book.
  - `{ "ch": 7, "at": "12:30", "set": { ... } }`: time within a chapter. `ch` is the chapter number the grey line shows (Audible's chapter list, where 0 is usually "Opening Credits").
- Built-in variables: `{chapter}` (chapter name), `{time}` (time in chapter), `{bookTime}`, `{book}`.

The grey line at the bottom shows the current chapter, its number and both positions, so you can copy times straight into the timeline.

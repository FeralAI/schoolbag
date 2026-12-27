# State (Dec 26 2026)
Overwritten each session (`/handoff`). Device tests: `thor-queue.md`.
## Versions
- App: 0.8.0 released Dec 26 (11b49e8, includes T186). Main matches it.
- Mod: 0.8.0 uploaded to the Workshop Dec 26 (public, 8776df1, run 52028799080).
- New Workshop description (E, "More room to cry.") is in `metadata.xml`, not uploaded; Sean adds the gallery images on Steam.
## Just changed
- 0.8.0 released, app and mod. ROADMAP now has the Tainted Isaac marker before 1.0 (Sean).
- README has Sean's real Planetarium screenshot (`schoolbag-art` `readme/`, copied by `tools/readme_shots.py`).
## Verified
- Before the release: `tools/check.sh all` 66 passed, none skipped. `check_mod` failed once on an earlier run and passed on reruns. App and README pictures workflows passed; release assets all attached.
- On the Thor: T173 (R Key restart) passed. Most of the rest of 0.8.0 has not been run on the device (`thor-queue.md`).
- README claims were not all checked against the code.
- Unconfirmed against the real game: `HasTrinket(id, true)`, `HasPlayerForm(15)`, the locked-room display flags, the Dice Bag die's slot, the victory lap flag frame, Duality's total, `ItemConfig.TAG_*` names, held actives in `GetCollectibleNum`, `CountSeedEffects`. T102's brightness step was seen in one run only.
## Open problems
- T184: with the HUD hidden, the game's item descriptions ON/OFF banner doesn't show (known issue in README).
- T183 (book icon): `Options` doesn't expose the setting, so not built.
- T186: some Japanese and one Chinese tapped names may overrun (estimated widths).
- Christmas names are English only; a mid-session language change could keep them in the banner.
- Korean, Japanese and Chinese banners drop characters, so English is sent for them.
- Kept as is (Sean): the paused Settings header overlaps; `main.lua` until after 1.0; the launch fade (he might want the welcome screen ~5 s earlier).
- Not built: Tainted Isaac's "swapped next" marker and more changing actives (need a Thor probe). The Bag's result and the Urn of Souls count aren't possible without REPENTOGON.
- `STATE_FULL_MAP_EFFECT` isn't read, so The World and the like may not light the map icons.
- `check_boss_layout`, `check_mod`, SpotCheck and TuckCheck have each failed once and passed on reruns.
- T148: pickup animation names, two-trinket order and fading come from code and other mods. T125: no early fade on the first run after launch; closing on the death screen leaves that run showing.
- Fortunes and the Boss Rush wave count may be lost while the game's HUD is hidden (Thor check queued). With a panel open on My Stuff!, the curse or goal name may cover the scroll-down arrow (not rechecked since T178).
## Next
- Sean: update the app (Obtainium), re-tick the mod (0.8.0) in GameNative, then `thor-queue.md`, T186 and T172 first.
- Then 1.0: `ROADMAP.md` has what's before it.
- Sean adds the gallery images and says when to upload the description (mock-ups: `schoolbag-art` `workshop-page-2026-12-25/`, `workshop-description-2026-12-26/`).
- Sean looks over the not-drawn menu states: `schoolbag-art` `tools/mockups/3dsplus/menus-built-2026-12-25/`.
- 1.0 audit (Dec 21): nine proposals waiting on Sean; project doc `claude/Audit - 1.0 recommendations (Dec 21).md`.

# State (Dec 27 2026)
Overwritten each session (`/handoff`). Device tests: `thor-queue.md`.
## Versions
- App: 0.8.0 is the latest public release. Main is 0.8.1 (c05acb5), not released; test build 0.8.1-test.189.
- Mod: 0.8.2 (T189 to T191) on the Workshop (public), uploaded Dec 27.
## Just changed
- T191: smelted trinket order saved with the run; a held trinket is dropped from the smelted list unless the multiplier shows a smelted copy. `check.sh mod` 27 passed; not run on the Thor. How the held NO! got listed is not reproduced.
- T190: smelted trinkets now found for My Stuff! (`HasTrinket(id)`, lent effects skipped). `check.sh mod` 27 passed; not run on the Thor.
- T189 (issue #3): Lucky Penny shows the Luck Up banner with the HUD hidden. `check.sh mod` 27 passed and CI's Mod workflow passed; detection by the coin's "Collect" animation is unconfirmed on device.
- T187, draw in colour: paint scrap, any-colour popup, blocky lines (Fine 18, Bold 30) with no pale edge. Mock-ups and stills: `schoolbag-art` `draw-colour-2026-12-26/`.
- T188: the scrap and popup are sprites from the Wii U side scrap (Sean's pick C), the popup has a wider margin and dims the screen behind it. Mock-ups and built stills: `paint-scrap-art-2026-12-26/`.
## Verified
- T188: `tools/check.sh app` 39 passed; built stills compared with the picks. No verifier pass.
- T187: CI's App workflow passed on 1ac0dd1. A verifier pass found two touch bugs, both fixed afterwards (not re-verified).
- Nothing in T187 or T188 has run on the Thor. Mod checks were not run for T187/T188 (no mod change).
- Unconfirmed against the real game (from 0.8.0): `HasTrinket(id, true)`, `HasPlayerForm(15)`, the locked-room display flags, the Dice Bag die's slot, the victory lap flag frame, Duality's total, `ItemConfig.TAG_*` names, held actives in `GetCollectibleNum`, `CountSeedEffects`.
## Open problems
- Dec 27: long stall on continuing a run (minutes, then 15-20 s after force close), with Isaac, GameNative and Schoolbag restarted. Later continues were fast, without and with the app. Cause unknown; Isaac patched Dec 24 and 25.
- Dec 27: at times a held direction sticks on entering a room and input stops (force close needed). Sean suspects GameNative or Steam; unconfirmed.
- Issue #3 (not replied to): eternal heart missing on the top screen, suspected crop of the white half (unconfirmed, Thor check queued). Also not drawn with no red or bone containers. White fire map mark: check the game's map first. Stat suggestions undecided.
- T187: Jacob and Esau show no passive icons while drawing; the popup covers part of the map and co-op's right page arrow. SpotCheck's timing limit failed twice and passed on reruns.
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
- Sean: finish T191 on the Thor (order after quit and continue, two smelted at once, duplicates). Seen Dec 27: new smelts in order, held trinket not listed. Trinkets smelted before 0.8.2 keep the wrong order (expected).
- Sean: check the Lucky Penny banner (T189); T190 seen working Dec 27.
- Sean: eternal heart test; more 0.8.1 changes; try T187 and T188 on the Thor with test build 0.8.1-test.189.
- Still waiting from 0.8.0: `thor-queue.md`, T186 and T172 first.
- Then 1.0: `ROADMAP.md`. 1.0 audit (Dec 21): nine proposals waiting on Sean (project doc `claude/Audit - 1.0 recommendations (Dec 21).md`).

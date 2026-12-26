# State (Dec 26 2026)
Overwritten each session (`/handoff`). Device tests: `thor-queue.md`.
## Versions
- App: 0.7.7 released Dec 24 (3f6cf50). Main is 0.8.0, not released; test build v0.8.0-test.184 (8b298f1, Dec 26) has HOHOHO and everything before it, not T186 (needs a new test build).
- Mod: main is 0.8.0 (T185, probes removed), not uploaded (c4cf70f: `check.sh all` 66 passed, CI Mod passed; not run in the game). 0.7.24 uploaded to the Workshop Dec 26 (public, 8705388), still with the probes. New Workshop description not uploaded; Sean adds the gallery images on Steam.
## HOHOHO update support (Dec 26)
- T180 to T182 built and pushed (fdb2252, d036dd5, b028acf; art 118a5d5a): bundle rebuilt from the Dec 26 extraction, Christmas item names/art, no-achievements trophy, tree and present map icons. `check.sh all` 66 passed, CI passed, verifier found no blocking defects. Not run in the game.
- T183 (book icon): `Options` doesn't expose the setting (Sean's Thor reading, Dec 26), so not in 0.8.0. The probe is out of main (T185).
- Left as is: Christmas names are English only; a mid-session language change could keep the English ones in the banner (the game has no language setting).
- Next goal margin, T186 (f4f91bc): the block starts right of the bottom-left doodle, unlock icons moved left. `check.sh app` 39 passed, App workflow passed; not in a test build, not run on the Thor. Some Japanese and one Chinese tapped names may overrun (estimated widths).
## Latest (Dec 25 and 26): transformations and My Stuff! paging
- T178 (fe50d9b; art fee9c2f): two item rows for a transformed brother; side arrows page My Stuff! (by the names for Jacob and Esau); one player with a panel open keeps up and down arrows. `check.sh app` 36 passed, App workflow passed; in test.178, not run on the Thor. Stills in `schoolbag-art` `.../paging-2026-12-26/built/`.
- T176 (3d29ef3; art df7dc4d): new transformation shelf and Items page layout, from Sean's picks. `check.sh app` 36 passed, App workflow passed; in test.178, not run on the Thor. Stills in `schoolbag-art` `.../transformations-g-variants-2026-12-25/built/`.
- T175: the mod's transformation banner (0.7.23). `check.sh mod` 27 passed; not run in the game. Uploaded Dec 26. English names until the art bundle is rebuilt.
## Workshop page (Dec 25)
- Mock-ups in `schoolbag-art` `tools/mockups/3dsplus/workshop-page-2026-12-25/`. Sean picked B (its description is 8d9108b; CI Mod passed). Open: C or D (ten images, longer text). Several images show 0.8.0 features.
## Earlier on Dec 25: T169 to T171 built and pushed (2629f6d), in test.172, not released
- Help (Set up, Controls, Problems), About (Credits), Performance (Details). All nine stills match pixel for pixel; `check.sh app` 36 passed; CI (App, APK build) passed. Not run on the Thor. Not-drawn states for Sean to check: `schoolbag-art` `tools/mockups/3dsplus/menus-built-2026-12-25/` (pushed). T171 shortened the Controller line and cuts long values with "...".
## Verified
- T168's full `build_bundle.py` was not run. bd44570 (T167, T168): `tools/check.sh` app 36 and mod 27 passed, and CI passed (App, Mod). The verifier's one finding on T167 was fixed. `/watch` was tried in Chrome with the live view's style, not in the game.
- T158 to T166: `tools/check.sh all` passed for each, CI passed, the verifier found no defects. None of it has run in the game.
- Unconfirmed against the real game: `HasTrinket(id, true)`, `HasPlayerForm(15)`, the locked-room display flags, the Dice Bag die's slot, the victory lap flag frame, Duality's total. Still unconfirmed from T156, T157: `ItemConfig.TAG_*` names, held actives in `GetCollectibleNum`, `CountSeedEffects`. T102's brightness step was seen in one run only.
## Open problems
- T184: with the HUD hidden, the game's item descriptions ON/OFF banner doesn't show. Known issue in README for 0.8.0; fix later.
- Kept as is (Sean): the paused Settings header overlaps; `main.lua` until after 1.0; the launch fade (he might want the welcome screen ~5 s earlier).
- Not built: Tainted Isaac's "swapped next" marker and more changing actives (need a Thor probe). The Bag's result and the Urn of Souls count aren't possible without REPENTOGON.
- `STATE_FULL_MAP_EFFECT` isn't read, so The World and the like may not light the map icons.
- `check_boss_layout`, SpotCheck and TuckCheck have each failed once and passed on reruns.
- T148: pickup animation names, two-trinket order and fading come from code and other mods. T125: no early fade on the first run after launch; closing on the death screen leaves that run showing.
- Fortunes and the Boss Rush wave count may be lost while the game's HUD is hidden (Thor check queued). With a panel open on My Stuff!, the curse or goal name may cover the scroll-down arrow (not rechecked since T178; no ticket). README now describes 0.8.0 (not yet released; checked against the changelog, not the code) with T173's restart line. ROADMAP lists the new menus.
## Next
- **Sean (Dec 26, pm):** release app and mod as 0.8.0 tonight (mod 0.7.24 is up; test.184 is out). The final mod upload is **0.8.0** (Sean); its code and CHANGELOG block are ready (T185), upload on Sean's say-so.
- Closed Dec 26: T13, T85, T111 (Next goal shows on the Thor); dropped T21, T27, T29, T33.
- Sean picks Workshop C, D or a mix; adds the gallery images on Steam; says when to upload the description (suggested: with 0.8.0).
- **Before the 0.8.0 release:** T173 (R Key restart, replaces Select + X) passed on the Thor (Dec 26). T172 and T179 are in test.184, not yet run on the Thor. Until 0.8.0 is released, app 0.7.7 players on mod 0.7.24 have no restart control.
- T167 on the Thor (Dec 26): *Restart now* works while paused; language reads `en`, and Repentance+ has no language setting. Korean, Japanese and Chinese banners drop characters, so T172 sends English for them.
- Sean looks over the not-drawn states, before release. New README pictures are not drawn.
- Sean: re-tick the mod (0.7.24) in GameNative, then the tests in `thor-queue.md`.
- 1.0 audit (Dec 21): nine proposals waiting on Sean (the readable `--luadebug` on Help is in the new design); project doc `claude/Audit - 1.0 recommendations (Dec 21).md`. `ROADMAP.md` has 0.8.0 and 1.0.

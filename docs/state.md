# State (Dec 27 2026)
Overwritten each session (`/handoff`). Device tests: `thor-queue.md`.
## Versions
- App: 0.8.1 is the latest public release (Dec 27, from 01ed5cb); main matches it. The next app change raises `versionName`.
- Mod: 0.8.4 (T189 to T193) on the Workshop (public), uploaded Dec 27 from e9c32f8.
## Just changed
- T193, mod 0.8.4: the fortune paper is 90% solid (230 of 255; the game's own is 200), Sean's pick 1, through our own `schoolbag_fortune.anm2` on the game's sheet.
- T192, mod 0.8.3: the mod draws the game's fortune paper while the HUD is hidden (fortune machine, Fortune Cookie, Rules Card, "You feel blessed!"). Sean picked mock-up A, the game's exact look, measured from his Thor video. The line is a random one from the game's list (mods can't read the game's pick). The words are new in `schoolbag-art` `art/strings/` (cc040194), so it needs test build 190 or later. Background: project doc `claude/Research - fortunes on the top screen (Dec 27).md`.
- T191: smelted trinket order saved with the run; a held trinket is dropped from the smelted list unless the multiplier shows a smelted copy. `check.sh mod` 27 passed; not run on the Thor. How the held NO! got listed is not reproduced.
- T190, T189 (issue #3): smelted trinkets show in My Stuff! (seen working Dec 27); Lucky Penny shows the Luck Up banner with the HUD hidden (confirmed on the Thor, Sean, Dec 27).
- T187, draw in colour: paint scrap, any-colour popup, blocky lines (Fine 18, Bold 30) with no pale edge. Mock-ups and stills: `schoolbag-art` `draw-colour-2026-12-26/`. T188: the scrap and popup are sprites from the Wii U side scrap (Sean's pick C), the popup has a wider margin and dims the screen behind it. Mock-ups and built stills: `paint-scrap-art-2026-12-26/`.
## Verified
- T193: `check.sh mod` 28 passed, CI passed on e9c32f8, still matches the mock-up pixel for pixel. Not run on the Thor.
- T192: `check.sh mod` 28 passed, `check.sh app` 39 passed, CI's Mod workflow passed on 07121d6; stills match mock-up A pixel for pixel. On the Thor (Sean, Dec 27): with the HUD hidden, a fortune machine's fortunes show and look good, and a prize shows no paper.
- T187, T188: `check.sh app` 39 passed, CI's App workflow passed on 1ac0dd1, stills compared with the picks. A verifier found two touch bugs in T187, both fixed afterwards (not re-verified). On the Thor (Sean, Dec 27): colours, picker and lines are good to go for now.
- Unconfirmed against the real game (from 0.8.0): `HasTrinket(id, true)`, `HasPlayerForm(15)`, the locked-room display flags, the Dice Bag die's slot, the victory lap flag frame, Duality's total, `ItemConfig.TAG_*` names, held actives in `GetCollectibleNum`, `CountSeedEffects`.
## Open problems
- Dec 27: long stall on continuing a run (minutes, then 15-20 s after force close), with Isaac, GameNative and Schoolbag restarted. Later continues were fast, without and with the app. Cause unknown; Isaac patched Dec 24 and 25.
- Dec 27: at times a held direction sticks on entering a room and input stops (force close needed). Sean suspects GameNative or Steam; unconfirmed.
- Issue #3 (MrTevan; Sean replied Dec 27, waiting on an answer): eternal heart missing on the top screen, suspected crop of the white half (unconfirmed, Thor check queued). Also not drawn with no red or bone containers. White fire: Sean doesn't think the game's own map marks it; asked which map mods they use. Stats: asked whether a brief name and new number on a change is enough; undecided. New ideas, undecided: hold an icon to drop a pill or trinket, tap an item to use it. Can't tell a pill from the second active: asked what they mean. Likely gap, from the code only: with a pocket active and a pill or card held, the app draws each in its own fixed spot and shows nowhere which one is in use (`Hud.pocketActive`, `Hud.pocketColumn`; the mod sends both slots). Any fix needs mock-ups first; theirs is to darken the one not in use.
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
- T193 unproven: that the game finds its paper sheet from our file (words with no paper would mean it doesn't; the fallback wouldn't catch that). T192 unproven: whether the game plays the paper's swish itself with the HUD hidden; how it layers the Rules Card's banner and paper.
- The Boss Rush wave count may be lost while the game's HUD is hidden (Thor check queued). With a panel open on My Stuff!, the curse or goal name may cover the scroll-down arrow (not rechecked since T178).
## Next
- Sean: a fortune with mod 0.8.4 and app 0.8.1: solid enough, paper there, one swish.
- Sean: finish T191 on the Thor (two smelted at once, duplicates). Seen Dec 27: order right, also after quit and continue; held trinket not listed. Trinkets smelted before 0.8.2 keep the wrong order (expected).
- Sean: eternal heart test.
- Still waiting from 0.8.0: `thor-queue.md`, T186 and T172 first.
- Then 1.0: `ROADMAP.md`. 1.0 audit (Dec 21): nine proposals waiting on Sean (project doc `claude/Audit - 1.0 recommendations (Dec 21).md`).

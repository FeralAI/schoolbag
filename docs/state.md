# State (Dec 28 2026)
Overwritten each session (`/handoff`). Device tests: `thor-queue.md`.
## Versions
- App: 0.8.2 is the latest public release (Dec 28, from a4244e1); main is at 0.8.3 (T198), **not released**.
- Mod: 0.8.6 on the Workshop (public), uploaded Dec 28, about 1:50 am, from 2162c6b (T196, eternal heart). main is at 0.8.7 (T197, T198), **not uploaded** (Sean: not yet).
## Just changed
- T198 (mod 0.8.7, app 0.8.3; pushed, **neither uploaded nor released**): a Lucky Penny shows an item-style banner, "Lucky Penny" / "Luck up" (replaces T189's pill banner). Art repo strings pushed. `check.sh all` 69 passed; no Android build, not run in the game.
- T197 (mod 0.8.7): the eternal heart goes on the first heart when there are no red or bone containers; Curse of the Unknown now hides Jacob and Esau's hearts and lives with the HUD hidden. `check.sh mod` 29 passed; not run in the game, no verifier. Guesses: black hearts act like soul; with a bone heart behind soul hearts it stays on the bone; The Forgotten and The Soul each report their own count.
- T194 (mod 0.8.5) and T195 (app 0.8.2): the freeze at a run's start. The app sent the game's words (106 KB) again whenever the mod took over 5 s to read them, and the mod read every copy in full with the game's slow `json.decode`. In public app 0.8.0 and 0.8.1 (since T172). The mod now answers first and reads a slice a frame with its own reader, reports `wordsId`, drops requests the app gave up on, reads its save once a run start, reads only the new part of the log, remembers a folder listing that found nothing (7 days), and has a `timings` line on `/watch`. The app sends only what's missing, from its own thread, at most four times a run. The mod alone should end the loop, also for app 0.8.0 and 0.8.1.
- Released earlier on Dec 27: T187 to T193 (CHANGELOG 0.8.1).
## Verified
- T194, T195: `check.sh all` 69 passed; CI passed on 854ccc7, the Android build included. With a pretend 12 s read: mod 0.8.4 takes 5 sends and 12 s frames, 0.8.5 one send and 0.02 s. A verifier passed both (900 simulated run starts saved the same as 0.8.4; old and new app and mod in every pair); its findings were fixed afterwards, checked but not re-verified. On the Thor (Sean, Dec 28, about an hour after the release): "so far it runs great". Dec 28, later: five exit-and-continue cycles, all fast (his words: perfect). His eternal heart video showed `/watch`: a longest gap of 838 ms, 1.22 ms of it the mod's.
- On the Thor (Sean, Dec 27): fortunes show and look good, a prize shows no paper (T192); colours, picker and lines are good for now (T187, T188); Lucky Penny's banner (T189); smelted trinkets show (T190). T193 not run there.
- Unconfirmed against the real game (from 0.8.0): `HasTrinket(id, true)`, `HasPlayerForm(15)`, the locked-room display flags, the Dice Bag die's slot, the victory lap flag frame, Duality's total, `ItemConfig.TAG_*` names, held actives in `GetCollectibleNum`, `CountSeedEffects`.
## Open problems
- The run-start freeze (Sean's video, Dec 27, over 3 minutes): T194 and T195 fit it and it hasn't come back so far (Dec 28), but it came and went before, so the cause isn't proven on the Thor, nor why the read sometimes takes over 5 s there. `/watch`'s `timings` says how much of the longest frame gap was the mod's. Not looked at separately in the real game: the wrapper that times every callback (`mod.AddCallback`), `utf8`, `os.date`.
- Bag of Crafting in co-op: a saved bag can be lost when the player before has none (`saveRun` uses `#run.bags`). Older than 0.8.5, found by its tests, not fixed.
- Dec 27: at times a held direction sticks on entering a room and input stops (force close needed). Sean suspects GameNative or Steam; unconfirmed.
- Issue #3 (MrTevan; Sean replied Dec 27, waiting on an answer): eternal heart confirmed on the Thor (Dec 28, the white half drawn wrong), fixed by T196 (mod 0.8.6), not yet seen on the Thor; Tevan told it's fixed (Dec 28). With only soul hearts it was still missing (Sean, Dec 28, game HUD shows it on the first soul heart); T197 fixes that in 0.8.7. A correction to Tevan waits for the upload. White fire: Sean doesn't think the game's own map marks it; asked which map mods they use. Stats: asked whether a brief name and new number on a change is enough; undecided. New ideas, undecided: hold an icon to drop a pill or trinket, tap an item to use it. Can't tell a pill from the second active: asked what they mean. Likely gap, from the code only: with a pocket active and a pill or card held, the app draws each in its own fixed spot and shows nowhere which one is in use (`Hud.pocketActive`, `Hud.pocketColumn`; the mod sends both slots). Any fix needs mock-ups first; theirs is to darken the one not in use.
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
- Sean: re-tick the mod in Manage Workshop (0.8.6). Continues passed (five, Dec 28); the `timings` line after a fresh launch is still welcome. App 0.8.2 was released without a test build; it runs well on the Thor so far (Dec 28). Still to confirm: banners have their words after reopening Schoolbag mid-run, and the game's HUD doesn't flash back at a run's start. If it misbehaves, app 0.8.1 with mod 0.8.5 works as a fallback on paper (tested off-device only).
- Sean: a fortune with mod 0.8.5 and app 0.8.2: solid enough, paper there, one swish.
- Sean: finish T191 on the Thor (two smelted at once, duplicates). Seen Dec 27: order right, also after quit and continue; held trinket not listed. Trinkets smelted before 0.8.2 keep the wrong order (expected).
- Sean: say when to upload mod 0.8.7, then the eternal heart checks (`thor-queue.md`).
- Still waiting from 0.8.0: `thor-queue.md`, T186 and T172 first.
- Then 1.0: `ROADMAP.md`. 1.0 audit (Dec 21): nine proposals waiting on Sean (project doc `claude/Audit - 1.0 recommendations (Dec 21).md`).

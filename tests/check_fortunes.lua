-- Checks the fortune paper the mod draws while the game's HUD is hidden (T192):
-- when a fortune machine, a Fortune Cookie, the Rules Card and "You feel
-- blessed!" bring it up, and where its paper, words and swishes go.
-- Usage (from the repo root): lua5.3 tests/check_fortunes.lua   (needs LuaSocket)
local socket = require("socket")
local failures = 0
local DIAG
local function check(cond, msg)
  print((cond and "  ok   " or "  FAIL ") .. msg .. (cond and "" or ("   [" .. tostring(DIAG) .. "]")))
  if not cond then failures = failures + 1 end
end

SchoolbagServer, SchoolbagHudHidden, SchoolbagStrings, SchoolbagBannerLines = nil, nil, nil, nil
dofile("tests/stub_isaac.lua")
local json = require("json")
W.render, W.curses, W.cards, W.pills = 0, 0, {}, {}

local calls = {}
Vector = function(x, y) return { X = x, Y = y } end
KColor = function(r, g, b, a) return { r, g, b, a } end
Isaac.GetScreenWidth = function() return 480 end
Isaac.GetScreenHeight = function() return 270 end
Isaac.GetTextWidth = function(s) return #s * 6 end
Sprite = function()
  local spr = {}
  function spr:Load(path) self.path = path end
  function spr:IsLoaded() return not (W.unloadable or {})[self.path] end
  function spr:SetFrame(anim, f) self.anim, self.frame = anim, f end
  function spr:Render(pos) calls[#calls + 1] = { kind = "sprite", path = self.path, anim = self.anim, frame = self.frame, x = pos.X, y = pos.Y } end
  function spr:RenderLayer(_, pos) self:Render(pos) end
  return spr
end
Font = function()
  local f = {}
  function f:Load(path) self.path = path end
  function f:IsLoaded() return true end
  function f:DrawString(s, x, y, col, box, centre)
    calls[#calls + 1] = { kind = "font", text = s, font = self.path, x = x, y = y, sx = 1, sy = 1, box = box, centre = centre, col = col }
  end
  function f:DrawStringScaled(s, x, y, sx, sy, col, box, centre)
    calls[#calls + 1] = { kind = "font", text = s, font = self.path, x = x, y = y, sx = sx, sy = sy, box = box, centre = centre, col = col }
  end
  function f:GetStringWidth(s) return utf8.len(s) * 10 end -- 10 points a letter
  return f
end
local finds = 0 -- times the mod listed the room's fortune machines
local findByType = Isaac.FindByType
Isaac.FindByType = function(t, v, ...)
  if t == 6 and v == 3 then finds = finds + 1 end
  return findByType(t, v, ...)
end

dofile("mod/schoolbag/main.lua")

local function frames(n)
  for _ = 1, n do
    calls = {}
    W.render = W.render + 1
    if not W.paused then
      W.frame = W.frame + 1
      fire(ModCallbacks.MC_POST_UPDATE)
    end
    fire(ModCallbacks.MC_POST_RENDER)
  end
end
local function request(method, path, body, keep)
  local c = assert(socket.connect("127.0.0.1", 8089))
  local head = method .. " " .. path .. " HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n"
  if body then head = head .. "Content-Type: application/json\r\nContent-Length: " .. #body .. "\r\n" end
  c:send(head .. "\r\n" .. (body or ""))
  local saved = calls
  frames(1)
  if keep then saved = calls end
  if path == "/strings" then frames(3) end -- the words are read after the answer, a slice a frame
  c:settimeout(2)
  local reply = c:receive("*a") or ""
  c:close()
  calls = saved
  return reply
end
-- n frames with the app reading twice a second, like it would (keeps the HUD hidden)
local function run(n)
  for _ = 1, n do
    if W.render % 30 == 0 then request("GET", "/state", nil, true) else frames(1) end
  end
end

local PAPER, GAMES = "gfx/ui/schoolbag_fortune.anm2", "gfx/ui/ui_fortunepaper.anm2"
local function paper()
  for _, x in ipairs(calls) do if x.path == PAPER then return x end end
end
local function lines() -- the fortune's words this frame: everything written after the paper
  local out, after = {}, false
  for _, x in ipairs(calls) do
    if x.path == PAPER then after = true elseif after and x.kind == "font" then out[#out + 1] = x end
  end
  return out
end
local function said()
  local out = {}
  for _, l in ipairs(lines()) do out[#out + 1] = l.text end
  DIAG = (paper() and (paper().anim .. ":" .. paper().frame .. " ") or "no paper ") .. table.concat(out, " / ")
  return table.concat(out, " / ")
end
local function none() said() return paper() == nil end
local function clear() run(120) end -- past the longest paper

local function send(words) request("POST", "/strings", json.encode(words)) end

-- fortune machines. RNG values are the stub's.
local TO_ROLL = 2.3283061589829401e-10
local SHIFT = 17
local function seedWhose(test) -- a seed whose next roll, at the machine's shift, passes
  local r = RNG()
  for s = 1000, 200000 do
    r:SetSeed(s * 7919, SHIFT)
    if test(r:Next() * TO_ROLL) then return s * 7919 end
  end
  error("no such seed")
end
local general = seedWhose(function(x) return x > 0.3 end)
local special = seedWhose(function(x) return x < 0.02 end)
local function machine(seed, hash)
  local rng = RNG()
  rng:SetSeed(seed or general, SHIFT)
  local m = { Variant = 3, Position = { X = 0, Y = 0 }, anim = "Idle", rng = rng, hash = hash or "machine" }
  W.slots = { m }
  return m
end
-- one payment's prize: `rolls` of the drop RNG while "Prize" plays, then one frame
local function play(m, rolls, after)
  run(2)
  m.anim = "Prize"
  for _ = 1, rolls do m.rng:Next() end
  if after then after() end
  run(1)
end
local function newRoom() fire(ModCallbacks.MC_POST_NEW_ROOM) end
local function pickup() fire(ModCallbacks.MC_POST_PICKUP_INIT, {}) end

fire(ModCallbacks.MC_POST_GAME_STARTED, false)
run(150)

Isaac.GetItemConfig().GetCard = function(_, c) return { Name = "Card " .. c } end

print("an app that sent no fortunes")
local m = machine()
play(m, 1)
check(none(), "a machine's fortune: no paper")
fire(ModCallbacks.MC_PRE_USE_ITEM, 557, RNG(), PLAYER)
fire(ModCallbacks.MC_USE_ITEM, 557, RNG(), PLAYER)
run(2)
check(none(), "a Fortune Cookie: no paper")
fire(ModCallbacks.MC_USE_CARD, 44, PLAYER, 0)
run(2)
check(none(), "the Rules Card: no paper")
W.roomType, W.slots = 13, {}
newRoom()
run(2)
W.angelBonus = 0.1
run(1)
check(said() == "You feel blessed!", "\"You feel blessed!\" falls back to that English")
W.roomType, W.angelBonus = 4, 0
newRoom()
clear()

send({ FORTUNE_GENERAL_1 = "look to la luna", FORTUNE_SEEDS_1 = "HART BEAT", FORTUNE_RULES_1 = "rules", YOU_FEEL_BLESSED = "Blessed!" })

print("fortune machine")
finds = 0
W.slots = {}
newRoom()
run(60)
check(finds == 0, "a room without one: the machines aren't even listed")
m = machine()
run(5)
check(none(), "standing next to one: no paper")
local kept = m.rng:GetSeed()
run(5)
check(m.rng:GetSeed() == kept, "watching it doesn't advance its drop RNG")
play(m, 1)
local rolled = m.rng:GetSeed()
check(said() == "look to la luna", "one roll in Prize: a fortune")
run(3)
check(m.rng:GetSeed() == rolled, "nor does finding the shift index")
clear()
m.anim = "Idle"
play(m, 1)
check(said() == "look to la luna", "the next one too")
clear()
m = machine(special, "special")
play(m, 1)
check(said() == "HART BEAT", "a roll under 0.02: one of the special seeds")
clear()
for rolls = 3, 6 do
  m = machine(general, "prize" .. rolls)
  W.sounds = { [255] = true }
  play(m, rolls, pickup)
  check(none(), rolls .. " rolls and a pickup: a prize, no paper")
  W.sounds = nil
  clear()
end
m = machine(general, "boom")
W.sounds = { [255] = true }
run(2)
m.rng:Next()
m.rng:Next()
m.anim = "Death"
run(1)
check(none(), "an explosion: no paper")
W.sounds = nil
clear()
m = machine(general, "ball")
W.sounds = { [255] = true }
play(m, 4, function() W.slots = {} pickup() end)
check(none(), "the machine leaving for a Crystal Ball: no paper")
W.sounds = nil
clear()
m = machine(general, "idle")
run(2)
m.rng:Next()
run(1)
check(none(), "a roll outside Prize: no paper")
clear()

print("when no shift index matches")
local function odd(m2) m2.rng:SetSeed((m2.rng:GetSeed() * 31 + 12345) % 0xfffffffb + 1, SHIFT) end
m = machine(general, "odd1")
play(m, 0, function() odd(m) end)
check(said() == "look to la luna", "no spawn sound and no pickup: a general fortune")
clear()
m = machine(special, "odd2")
play(m, 0, function() odd(m) end)
check(said() == "look to la luna", "always from the general list")
clear()
m = machine(general, "odd3")
W.sounds = { [255] = true }
play(m, 0, function() odd(m) end)
check(none(), "the spawn sound playing: no paper")
W.sounds = nil
clear()
m = machine(general, "odd4")
play(m, 0, function() odd(m) pickup() end)
check(none(), "a pickup appeared: no paper")
clear()
W.slots = {}
newRoom()

print("Fortune Cookie")
local itemRng = RNG()
local function cookie(drop)
  fire(ModCallbacks.MC_PRE_USE_ITEM, 557, itemRng, PLAYER)
  if drop then pickup() end
  fire(ModCallbacks.MC_USE_ITEM, 557, itemRng, PLAYER)
  run(1)
end
local before = itemRng:GetSeed()
cookie()
check(said() == "look to la luna", "no drop: a fortune")
check(itemRng:GetSeed() == before, "the item's RNG isn't advanced")
clear()
cookie(true)
check(none(), "a drop: no paper")
clear()
pickup()
cookie()
check(said() == "look to la luna", "a pickup from before the use doesn't count")
clear()
fire(ModCallbacks.MC_PRE_USE_ITEM, 105, itemRng, PLAYER)
fire(ModCallbacks.MC_USE_ITEM, 105, itemRng, PLAYER)
run(2)
check(none(), "another item: no paper")

print("Rules Card")
fire(ModCallbacks.MC_USE_CARD, 1, PLAYER, 0)
run(2)
check(none(), "another card: no paper")
clear()
fire(ModCallbacks.MC_USE_CARD, 44, PLAYER, 0)
run(10)
check(said() == "rules", "the Rules Card: a rules fortune")
local banner, at, over
for i, x in ipairs(calls) do
  if x.path == "gfx/ui/ui_streak.anm2" then banner = i end
  if x.path == PAPER then at = i end
end
over = banner and at and at > banner
check(over, "its name banner is still there, with the paper over it")
clear()

print("You feel blessed!")
for _, place in ipairs({ { name = "sacrifice room", type = 13 }, { name = "room with a confessional", type = 4, slot = 17 } }) do
  W.roomType, W.angelBonus = place.type, 0.2
  W.slots = place.slot and { { Variant = place.slot, Position = { X = 0, Y = 0 } } } or {}
  newRoom()
  run(5)
  check(none(), place.name .. ": no paper on entering with a raised chance")
  W.angelBonus = 0.3 -- 0.3 - 0.2 comes out a hair under 0.1
  run(1)
  check(said() == "Blessed!", place.name .. ": the chance up by 0.1 says so, in the game's words")
  clear()
  W.angelBonus = 0.35
  run(2)
  check(none(), place.name .. ": a smaller rise: nothing")
end
W.roomType, W.slots, W.angelBonus = 4, {}, 0
newRoom()
run(5)
W.angelBonus = 0.5
run(2)
check(none(), "a rise in any other room: nothing")
W.roomType = 13
newRoom()
W.angelBonus = 0.9
run(2)
check(none(), "walking into a sacrifice room after a rise: nothing")
fire(ModCallbacks.MC_POST_NEW_LEVEL)
W.angelBonus = 1.0
run(1)
clear()
check(none(), "nor on a new floor")
W.roomType, W.angelBonus = 4, 0
newRoom()

print("the paper and its words")
local CASES = {
  { text = "i feel asleep!!!", anim = "Text", frames = 60, lines = { "i feel asleep!!!" } },
  { text = "meet strangers|without prejudice", anim = "Text2", frames = 81, lines = { "meet strangers", "without prejudice" } },
  { text = "some doors|require a blessing|carry them with you", anim = "Text3", frames = 105,
    lines = { "some doors", "require a blessing", "carry them with you" } },
}
for _, case in ipairs(CASES) do
  local n = #case.lines
  send({ FORTUNE_RULES_1 = case.text })
  clear()
  W.played = nil
  fire(ModCallbacks.MC_USE_CARD, 44, PLAYER, 0)
  run(20)
  local p = paper()
  check(p and p.anim == case.anim and p.frame == 20 and p.x == 240 and p.y == 64,
    n .. " line(s): " .. case.anim .. " in the middle, 64 down")
  local placed = #lines() == n
  for i, l in ipairs(lines()) do
    local ink = l.col[1] == 54 / 255 and l.col[2] == 47 / 255 and l.col[3] == 45 / 255 and l.col[4] == 1
    placed = placed and l.text == case.lines[i] and l.y == 48 + 21 * (i - 1) and l.x + l.box / 2 == 240
      and l.centre == true and l.sx == 1 and l.sy == 1 and l.font == "font/upheaval.fnt" and ink
  end
  said()
  check(placed, n .. " line(s): 16 above the anchor, 21 apart, centred, in ink")
  run(case.frames - 21)
  check(paper() and paper().frame == case.frames - 1, n .. " line(s): its last frame is " .. (case.frames - 1))
  run(1)
  check(none(), "and then it's gone")
  local played = table.concat(W.played or {}, ",")
  DIAG = played
  check(played == "17,18", n .. " line(s): one swish in, one out")
end

print("a line too wide for the paper")
local function shown(text)
  clear()
  send({ FORTUNE_RULES_1 = text })
  fire(ModCallbacks.MC_USE_CARD, 44, PLAYER, 0)
  run(20)
  local got = said()
  return paper() and paper().anim, got, #lines()
end
local anim, got, n = shown("Ты чувствуешь благословение!")
check(anim == "Text2" and got == "Ты чувствуешь / благословение!", "the Russian \"blessed\" takes two lines and the bigger paper")
local second = lines()[2]
check(second and second.y == 69 and second.x + second.box / 2 == 240, "the second centred, 21 lower")
anim, got = shown("You feel blessed!")
check(anim == "Text" and got == "You feel blessed!", "the English one stays on one")
anim, got = shown(("a"):rep(13) .. " " .. ("b"):rep(13))
check(anim == "Text" and #lines() == 1, "270 points: left as it is")
anim, got = shown("aaaa bbbbbbbbbbbb cc dddddddddd") -- 40/260, 170/130 or 200/100 points
check(anim == "Text2" and got == "aaaa bbbbbbbbbbbb / cc dddddddddd", "broken where the halves are most even")
anim = shown(("w"):rep(30))
check(anim == "Text" and #lines() == 1, "no space: left as it is")
anim, got, n = shown("some doors|require a blessing of the highest order|carry them with you")
check(anim == "Text3" and n == 3, "three lines stay three")
anim, got, n = shown("some doors|require a blessing of the highest order")
check(anim == "Text3" and got == "some doors / require a blessing / of the highest order", "two can become three")

-- the words fly with the paper (the anm2's "Center" null)
local function word(k)
  clear()
  send({ FORTUNE_RULES_1 = "abcd" }) -- 40 points wide in this font
  fire(ModCallbacks.MC_USE_CARD, 44, PLAYER, 0)
  run(k)
  return lines()[1]
end
local function at2(l, x, sx, sy)
  DIAG = l and ("%s %s %s %s"):format(l.x, l.y, l.sx, l.sy) or "no words"
  return l and math.abs(l.x - (240 + x - 20 * sx)) < 0.001 and math.abs(l.y - (64 - 16 * sy)) < 0.001
    and l.sx == sx and l.sy == sy
end
check(at2(word(1), -639, 2.6, 0.36), "frame 1: flying in, stretched, scaled about the anchor")
check(at2(word(5), 10, 0.95, 1.05), "frame 5: just past the middle")
check(at2(word(54), -20, 0.95, 1.1), "frame 54: drawn back")
local l = word(57)
DIAG = l and l.x
check(l and l.x > 240 + 300, "frame 57: off to the right with the paper")

print("swishes, pauses, the HUD")
clear()
W.played, W.sounds = nil, { [17] = true, [18] = true }
fire(ModCallbacks.MC_USE_CARD, 44, PLAYER, 0)
run(70)
check(W.played == nil, "the game already playing them: none of ours")
W.sounds = nil
clear()
send({ FORTUNE_RULES_1 = "first" })
fire(ModCallbacks.MC_USE_CARD, 44, PLAYER, 0)
run(20)
W.paused = true
frames(10)
check(said() == "first" and paper().frame == 20, "a short pause: stays, holding still")
frames(40)
check(none(), "hidden behind the pause menu")
W.paused = false
run(1)
check(said() == "first" and paper().frame == 21, "and carries on")
m = machine(general, "replace")
play(m, 1)
check(said() == "look to la luna" and paper().frame == 0, "a new fortune replaces the one showing")
W.slots = {}
clear()
W.played = nil
frames(600) -- the app stops reading: the game's HUD comes back
check(W.hudVisible == true, "the HUD is showing")
fire(ModCallbacks.MC_USE_CARD, 44, PLAYER, 0)
frames(5)
check(none() and W.played == nil, "nothing drawn or played with the HUD showing")

print("our animation file: the game's, less see-through")
-- The game's ui_fortunepaper.anm2 (not in this repo), in numbers. Keyframes:
-- x, x and y scale, delay, in-between.
local GAME = {
  { name = "Text", frames = 60, y = 0, w = 416, h = 64, last = "true", out = 55, hold = 42 },
  { name = "Text2", frames = 81, y = 64, w = 304, h = 80, last = "false", out = 76, hold = 63 },
  { name = "Text3", frames = 105, y = 144, w = 304, h = 112, last = "false", out = 100, hold = 87 },
}
local function expected(a)
  return { { -800, 300, 20, 1, "true" }, { -639, 260, 36, 1, "false" }, { -450, 220, 52, 1, "false" },
    { -250, 180, 68, 1, "false" }, { -70, 140, 84, 1, "false" }, { 10, 95, 105, 3, "true" },
    { 0, 100, 100, a.hold, "false" }, { 0, 100, 100, 4, "true" }, { -20, 95, 110, 5, "true" },
    { 800, 300, 20, 1, a.last } }
end
local file = io.open("mod/schoolbag/resources/" .. PAPER)
local xml = file and file:read("a") or ""
if file then file:close() end
local function attrs(tag)
  local t = {}
  for k, v in tag:gmatch('(%w+)="([^"]*)"') do t[k] = v end
  return t
end
local function frameList(block)
  local out = {}
  for tag in (block or ""):gmatch("<Frame (.-)/>") do out[#out + 1] = attrs(tag) end
  return out
end
-- everything a frame has besides what the keyframe itself says
local function plain(f, alpha)
  return f.YPosition == "0" and f.Visible == "true" and f.Rotation == "0" and f.AlphaTint == alpha
    and f.RedTint == "255" and f.GreenTint == "255" and f.BlueTint == "255"
    and f.RedOffset == "0" and f.GreenOffset == "0" and f.BlueOffset == "0"
end
local function same(f, k)
  return f ~= nil and tonumber(f.XPosition) == k[1] and tonumber(f.XScale) == k[2] and tonumber(f.YScale) == k[3]
    and tonumber(f.Delay) == k[4] and f.Interpolated == k[5]
end
check(xml:find('<Spritesheet Path="Effect_024.2_FortunePaper.png" Id="0"/>', 1, true) ~= nil
  and select(2, xml:gsub("<Animation Name=", "")) == 3, "the game's own sheet, three animations")
check(xml:find('<Event Name="SlideIn" Id="0"/><Event Name="SlideOut" Id="1"/>', 1, true) ~= nil
  and xml:find('<Null Name="Center" Id="0"/>', 1, true) ~= nil, "the same events and null")
for _, a in ipairs(GAME) do
  local block = xml:match('<Animation Name="' .. a.name .. '" FrameNum="' .. a.frames .. '" Loop="false">(.-)</Animation>')
  DIAG = a.name
  local root = frameList(block and block:match("<RootAnimation>(.-)</RootAnimation>"))
  check(#root == 1 and plain(root[1], "230") and same(root[1], { 0, 100, 100, a.frames, "false" }),
    a.name .. ": " .. a.frames .. " frames, the whole paper at 230 of 255")
  local layer = frameList(block and block:match("<LayerAnimations>(.-)</LayerAnimations>"))
  local centre = frameList(block and block:match("<NullAnimations>(.-)</NullAnimations>"))
  local keys, good = expected(a), #layer == 10 and #centre == 10
  for i, k in ipairs(keys) do
    local f = layer[i]
    good = good and same(f, k) and plain(f, "255") and f.XPivot == "144" and f.YPivot == "30" and f.XCrop == "0"
      and tonumber(f.YCrop) == a.y and tonumber(f.Width) == a.w and tonumber(f.Height) == a.h
    good = good and same(centre[i], k) and plain(centre[i], "255")
  end
  check(good, a.name .. ": every frame, crop, pivot and in-between as the game's")
  check(block ~= nil and block:find('<Trigger EventId="0" AtFrame="2"/><Trigger EventId="1" AtFrame="' .. a.out .. '"/>', 1, true) ~= nil,
    a.name .. ": the slides' events")
end

print("when our file won't load")
-- the mod loaded afresh (as luamod does), so the art is loaded again
local function reload(unloadable)
  fire(ModCallbacks.MC_PRE_GAME_EXIT, false)
  CALLBACKS, W.unloadable, W.hudVisible = {}, unloadable, nil
  dofile("mod/schoolbag/main.lua")
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
  run(150)
  send({ FORTUNE_RULES_1 = "rules" })
  fire(ModCallbacks.MC_USE_CARD, 44, PLAYER, 0)
  run(20)
end
local function drawn(path)
  for _, x in ipairs(calls) do if x.path == path then return true end end
  return false
end
W.roomType, W.slots, W.sounds = 4, {}, nil
reload({ [PAPER] = true })
check(drawn(GAMES) and not drawn(PAPER), "the game's ui_fortunepaper.anm2 stands in")
local words = {}
Isaac.RenderText = function(t) words[#words + 1] = t end
reload({ [PAPER] = true, [GAMES] = true })
DIAG = words[#words]
check(words[#words] == "rules" and not drawn(GAMES) and not drawn(PAPER), "neither loads: plain text")

print(failures == 0 and "all ok" or (failures .. " failed"))
os.exit(failures == 0 and 0 or 1)

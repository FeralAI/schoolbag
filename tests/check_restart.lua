-- Checks POST /restart (the app's R Key): only with the pause menu open, the game's restart command runs
-- from the render callback (the update callback doesn't run while paused), once; and Select while paused
-- leaves the app's Map press alone.
-- Usage (from the repo root): lua5.3 tests/check_restart.lua   (needs LuaSocket)
local failures = 0
local function check(cond, msg)
  print((cond and "  ok   " or "  FAIL ") .. msg)
  if not cond then failures = failures + 1 end
end

SchoolbagServer, SchoolbagHudHidden = nil, nil
dofile("tests/stub_isaac.lua")
W.render = 0
Vector = function(x, y) return { X = x, Y = y } end
KColor = function(r, g, b, a) return { r, g, b, a } end
Color = function(r, g, b, a, ro, go, bo) return { r = r, g = g, b = b, a = a, ro = ro or 0, go = go or 0, bo = bo or 0 } end
Isaac.GetScreenWidth = function() return 426.67 end
Isaac.GetScreenHeight = function() return 240 end
Isaac.GetTextWidth = function(s) return #s * 6 end
Isaac.GetTime = function() return 0 end
Sprite = function()
  local spr = { Scale = Vector(1, 1), Color = Color(1, 1, 1, 1) }
  function spr:Load() end
  function spr:IsLoaded() return true end
  function spr:ReplaceSpritesheet() end
  function spr:LoadGraphics() end
  function spr:SetFrame() end
  function spr:Render() end
  return spr
end
Font = function()
  local f = {}
  function f:Load() end
  function f:IsLoaded() return true end
  function f:DrawString() end
  function f:GetStringWidth(s) return #s * 5 end
  return f
end

-- held[ci] = { map = bool }
local held = {}
Input.IsActionPressed = function(action, ci)
  local h = held[ci]
  return action == ButtonAction.ACTION_MAP and h ~= nil and h.map == true
end
local cmds = {}
Isaac.ExecuteCommand = function(c) cmds[#cmds + 1] = c end

dofile("mod/schoolbag/main.lua")
fire(ModCallbacks.MC_POST_GAME_STARTED, false)

local function frames(n)
  for _ = 1, n do
    W.render = W.render + 1
    if not W.paused then
      W.frame = W.frame + 1
      fire(ModCallbacks.MC_POST_UPDATE)
    end
    fire(ModCallbacks.MC_POST_RENDER)
  end
end
-- the pause menu counts as open once the game has been paused 45 render frames (no REPENTOGON here)
local function pause() W.paused = true; frames(46) end
local function unpause() W.paused = false; frames(2) end
local function reset() held = {}; W.paused = false; frames(2); cmds = {} end

frames(5)
-- Select while paused isn't a Map press for the app (input.mapAt stays); one held through the
-- resume isn't fresh; a new press after the resume is
local socket = require("socket")
local json = require("json")
local function get(path)
  local c = assert(socket.connect("127.0.0.1", 8089))
  c:send("GET " .. path .. " HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n")
  c:settimeout(0)
  local buf = ""
  for _ = 1, 200 do
    frames(1)
    local data, _, partial = c:receive(65536)
    buf = buf .. (data or partial or "")
    local he = buf:find("\r\n\r\n", 1, true)
    if he then
      local len = tonumber(buf:sub(1, he):lower():match("content%-length:%s*(%d+)"))
      if len and #buf >= he + 3 + len then c:close(); return buf:sub(he + 4, he + 3 + len) end
    end
  end
  c:close()
end
local function mapAt() return json.decode(get("/state?hud=keep")).input.mapAt end
reset()
local base = mapAt()
frames(3)
held = { [0] = { map = true, x = false } }
frames(1)
local pressed = mapAt()
check(pressed > base, "Select in play moves mapAt")
reset()
local before = mapAt()
pause()
held = { [0] = { map = true, x = false } }
frames(10)
check(mapAt() == before, "Select pressed while paused leaves mapAt alone")
W.paused = false
frames(10)
check(mapAt() == before, "Select still held at resume isn't a fresh press")
held = {}
frames(2)
held = { [0] = { map = true, x = false } }
frames(2)
check(mapAt() > before, "a fresh press after the resume moves mapAt")

-- POST /restart
local run = Isaac.ExecuteCommand
fire(ModCallbacks.MC_POST_GAME_STARTED, false)
local function connect(path)
  local c = assert(socket.connect("127.0.0.1", 8089))
  c:send("POST " .. path .. " HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
  c:settimeout(0)
  return c
end
-- one render frame at a time until the whole answer is in: its status and body
local function answer(c)
  local buf = ""
  for _ = 1, 200 do
    frames(1)
    local data, _, partial = c:receive(65536)
    buf = buf .. (data or partial or "")
    local status, body = buf:match("^HTTP/1%.1 (%d+).-\r\n\r\n(.+)$")
    if status then c:close(); return status, body end
  end
  c:close()
end
local function post(path) return answer(connect(path or "/restart")) end
local function newRun()
  fire(ModCallbacks.MC_PRE_GAME_EXIT, false)
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
end

-- T203: a big chest (340) or trophy (370) taken: the ending's cutscene is no pause menu
local function screen() return SchoolbagBuildState().pauseScreen end
local function touch(variant, type)
  fire(ModCallbacks.MC_PRE_PICKUP_COLLISION, { Variant = variant, SubType = 0, GetSprite = function() return { IsPlaying = function() return false end } end },
    { Type = type or EntityType.ENTITY_PLAYER, Variant = 0 })
end
for _, variant in ipairs({ 340, 370 }) do
  newRun(); reset(); frames(400)
  touch(variant)
  frames(60) -- the jump in
  W.paused = true; frames(3000)
  check(screen() == false, variant .. ": the cutscene, however long, is not the pause menu")
  local st, body = post()
  check(st == "409" and #cmds == 0, variant .. ": and POST /restart is refused during it")
  W.paused = false; frames(30)
  W.paused = true; frames(600)
  check(screen() == false, variant .. ": nor is a load after a short gap")
  W.paused = false; frames(301)
  pause()
  check(screen() == true, variant .. ": a pause menu opened later is")
  unpause()
  touch(variant); W.paused = true; frames(100)
  fire(ModCallbacks.MC_POST_NEW_LEVEL)
  check(screen() == false, variant .. ": a new floor while still in the cutscene keeps it off")
  W.paused = false; frames(200)
  pause()
  check(screen() == true, variant .. ": the pause menu on the next floor is one")
  unpause()
end
newRun(); reset(); frames(400)
touch(340); frames(301); pause()
check(screen() == true, "a touch that started no cutscene expires")
unpause()
touch(340, EntityType.ENTITY_TEAR); pause()
check(screen() == true, "only a player's touch counts")
unpause()
touch(10); pause()
check(screen() == true, "another pickup doesn't count")

-- T206: ways in and out of rooms that fade are not the pause menu
local function len(n) W.paused = true; frames(n) end
local function done() W.paused = false; frames(200) end
local function refused() local st = post() return st == "409" and #cmds == 0 end
local function fade(what)
  len(100) -- the fade out, longer than the menu's 45 frames, before the room loads
  check(screen() == false, what .. ": no pause screen while the old room fades")
  check(refused(), what .. ": and POST /restart is refused")
  fire(ModCallbacks.MC_POST_NEW_ROOM)
  check(screen() == false, what .. ": none once the room has changed")
  len(300)
  check(screen() == false, what .. ": nor however long the load and fade in take")
  done()
end
newRun(); reset(); frames(400)
W.roomType = 2; fire(ModCallbacks.MC_POST_NEW_ROOM); frames(200)
fade("the card shop, going down from a shop")
W.roomType, W.roomIndex = 2, -13; fire(ModCallbacks.MC_POST_NEW_ROOM); frames(200)
fade("the card shop, going back up")
W.roomType, W.roomIndex = 16, -4; fire(ModCallbacks.MC_POST_NEW_ROOM); frames(200)
fade("a crawlspace's ladder")
W.roomType, W.roomIndex, W.ladder = 1, 45, true; fire(ModCallbacks.MC_POST_NEW_ROOM); frames(200)
fade("a crawlspace's stairs")
W.ladder = nil
for _, use in ipairs({ "MC_USE_ITEM", "MC_USE_CARD", "MC_USE_PILL" }) do
  fire(ModCallbacks[use], 1); frames(30); len(100)
  check(screen() == false, use .. ": a long pause right after it is not the menu at once")
  done()
end
newRun(); reset(); frames(400)
len(100); fire(ModCallbacks.MC_POST_NEW_ROOM)
check(screen() == false, "an ordinary room changing after the icon is up takes it down")
done()
-- a real pause still shows it, late where a fade was possible, at once elsewhere
newRun(); reset(); frames(400)
fire(ModCallbacks.MC_POST_NEW_ROOM); len(46)
check(screen() == true, "right after entering an ordinary room: the menu as before")
done()
for _, where in ipairs({ { "a shop", 2, 45 }, { "a room off the grid", 1, -13 }, { "a room with stairs", 1, 45, true } }) do
  W.roomType, W.roomIndex, W.ladder = where[2], where[3], where[4]; fire(ModCallbacks.MC_POST_NEW_ROOM)
  len(149)
  check(screen() == false, where[1] .. ": not yet at 149 frames")
  len(1)
  check(screen() == true, where[1] .. ": the menu at 150")
  done()
end
W.roomType, W.roomIndex, W.ladder = 4, 45, nil
fire(ModCallbacks.MC_USE_ITEM, 1); frames(121); len(46)
check(screen() == true, "two seconds after a use: the menu as before")
done()
fire(ModCallbacks.MC_POST_GAME_END, true); len(300)
check(screen() == false, "the game over screen is not the pause menu")
done()
newRun(); reset(); frames(400); len(46)
check(screen() == true, "and the next run's pause menu is")
done()

reset()
local st = json.decode(get("/state?hud=keep"))
check(st.mod.canRestart == true, "state says the mod can restart")
local status, body = post()
check(status == "409" and body == "not paused", "not paused: 409")
frames(100)
check(#cmds == 0, "and no command")

pause()
status, body = post()
check(status == "200" and body == "ok", "paused: 200 ok")
check(#cmds == 0, "the answer goes out before the command runs")
frames(1)
check(#cmds == 1 and cmds[1] == "restart", "the next frame runs the command, still paused")
post()
frames(5)
check(#cmds == 1, "a second post right after adds nothing")

reset(); newRun(); pause()
local a, b = connect("/restart"), connect("/restart")
answer(a); answer(b)
frames(100)
check(#cmds == 1, "two quick posts: one command")

reset(); newRun(); frames(200); pause()
a = connect("/restart")
W.render = W.render + 1
fire(ModCallbacks.MC_POST_RENDER) -- the post is read; the command would run on the next frame
check(#cmds == 0, "queued, not yet run")
fire(ModCallbacks.MC_PRE_GAME_EXIT, true)
fire(ModCallbacks.MC_POST_GAME_STARTED, true)
frames(5)
check(#cmds == 0, "a restart queued in the last frame of a run doesn't fire in the next")
a:close()

reset(); newRun(); pause()
local tries = 0
Isaac.ExecuteCommand = function() tries = tries + 1; error("no console") end
status = post()
frames(2)
check(status == "200" and tries == 1, "a failing command doesn't break the mod")
check(json.decode(get("/state?hud=keep")).mod.canRestart == true, "and it still answers")
Isaac.ExecuteCommand = run

reset()
fire(ModCallbacks.MC_PRE_GAME_EXIT, false)
fire(ModCallbacks.MC_POST_PLAYER_INIT or 9, {}) -- listening again while the next run loads
W.paused = true
frames(60)
status = post()
check(status == "409" and #cmds == 0, "no run: 409 and no command")

local watch = get("/watch")
check(not watch:find("Restart now", 1, true) and not watch:find("restartTest", 1, true), "/watch has no restart test left")

if failures > 0 then print(failures .. " failure(s)") os.exit(1) end
print("all ok")

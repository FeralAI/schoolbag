-- Checks the mod's server never makes the game wait, keeps connections open,
-- pushes the state over UDP to an app that says hello, measures itself, and
-- reports the game signals the app follows (the Map button, the pause menu).
-- Usage (from the repo root): lua5.3 tests/check_net.lua   (needs LuaSocket)
local socket = require("socket")
local failures = 0
local function check(cond, msg)
  print((cond and "  ok   " or "  FAIL ") .. msg)
  if not cond then failures = failures + 1 end
end

SchoolbagServer, SchoolbagUdp, SchoolbagHudHidden = nil, nil, nil
dofile("tests/stub_isaac.lua")
-- a clock that moves a little on every read, so the mod's timings are above zero
local fakeNow = 0
os.clock = function() fakeNow = fakeNow + 0.0001 return fakeNow end
dofile("mod/schoolbag/main.lua")
local json = require("json")
W.render = 0

-- one render frame (60 a second); a game update every other one unless paused;
-- returns the slowest render callback, in seconds
local function frames(n)
  local worst = 0
  for _ = 1, n do
    W.render = W.render + 1
    if not W.paused and W.render % 2 == 0 then
      W.frame = W.frame + 1
      fire(ModCallbacks.MC_POST_UPDATE)
    end
    local t = socket.gettime()
    fire(ModCallbacks.MC_POST_RENDER)
    worst = math.max(worst, socket.gettime() - t)
  end
  return worst
end

-- reads one HTTP reply by its Content-Length, running frames until it's all there
local function readReply(c)
  c:settimeout(0)
  local buf = ""
  for _ = 1, 200 do
    frames(1)
    local data, _, partial = c:receive(65536)
    buf = buf .. (data or partial or "")
    local headEnd = buf:find("\r\n\r\n", 1, true)
    if headEnd then
      local len = tonumber(buf:sub(1, headEnd):lower():match("content%-length:%s*(%d+)"))
      if len and #buf >= headEnd + 3 + len then
        return buf:sub(1, headEnd + 3), buf:sub(headEnd + 4, headEnd + 3 + len)
      end
    end
  end
  return buf, nil
end

frames(10)

print("keep-alive")
local c = assert(socket.connect("127.0.0.1", 8089))
c:send("GET /health HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
local head, body = readReply(c)
check(body == "ok" and head:find("Connection: keep%-alive"), "the first request on a connection is answered and it stays open")
c:send("GET /state HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
head, body = readReply(c)
local s = body and json.decode(body)
check(s and s.inRun == true, "a second request on the same connection is answered")
c:close()
frames(2)

print("web pages can't restart")
c = assert(socket.connect("127.0.0.1", 8089))
c:send("POST /restart HTTP/1.1\r\nHost: 127.0.0.1\r\nOrigin: https://example.com\r\nContent-Length: 0\r\n\r\n")
head = readReply(c)
check(head:find("^HTTP/1%.1 403") ~= nil, "a foreign page gets 403 on /restart")
c:close()
frames(2)
c = assert(socket.connect("127.0.0.1", 8089))
c:send("POST /restart HTTP/1.1\r\nHost: 127.0.0.1:8089\r\nOrigin: http://127.0.0.1:8089\r\n"
  .. "Sec-Fetch-Site: same-origin\r\nContent-Length: 0\r\n\r\n")
head = readReply(c)
check(head:find("^HTTP/1%.1 409") ~= nil, "/watch's own POST /restart isn't refused as foreign (409 here: not paused)")
c:close()
frames(2)

print("never waiting on a slow request")
c = assert(socket.connect("127.0.0.1", 8089))
c:send("GET /sta")
local worst = frames(5)
check(worst < 0.01, string.format("half a request doesn't hold the game up (slowest frame %.1f ms)", worst * 1000))
c:send("te HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n")
head, body = readReply(c)
s = body and json.decode(body)
check(s and s.inRun == true and head:find("Connection: close"), "the rest arrives later and gets its answer, then the connection closes")
c:close()
-- a client that connects and never sends anything is dropped after a while
c = assert(socket.connect("127.0.0.1", 8089))
frames(5 * 60 + 5)
c:settimeout(0.2)
local _, err = c:receive(1)
check(err == "closed", "an idle connection is closed after 5 seconds")
c:close()

print("the state pushed over UDP")
local u = assert(socket.udp())
u:setsockname("127.0.0.1", 0)
u:settimeout(0)
local function datagrams(n)
  local got = {}
  for _ = 1, n do
    frames(1)
    while true do
      local d = u:receive()
      if not d then break end
      got[#got + 1] = d
    end
  end
  return got
end
W.hudVisible = true
u:sendto("hello", "127.0.0.1", 8089)
local got = datagrams(2)
s = got[1] and json.decode(got[1])
check(s and s.inRun == true and s.mod.name == "Schoolbag", "a hello gets the state straight back")
frames(1)
check(W.hudVisible == false, "a hello counts as the app watching: the game's HUD is hidden")
datagrams(10) -- the HUD's change itself goes out
got = datagrams(30)
check(#got == 0, "nothing more while nothing changes (half a second)")
W.coins = (W.coins or 0) + 1
got = datagrams(8)
check(#got == 1, "a change goes out within a tenth of a second")
got = datagrams(60)
check(#got >= 1, "a heartbeat at least once a second, even with no change")
u:sendto("hello keep", "127.0.0.1", 8089)
datagrams(2)
check(W.hudVisible ~= false, "\"hello keep\" reads without hiding the game's HUD")
u:sendto("hello", "127.0.0.1", 8089)
datagrams(2)
got = datagrams(3 * 60 + 10)
local after = datagrams(70)
check(#after == 0, "no hello for 3 seconds: the mod stops sending")
frames(3 * 60)
check(W.hudVisible ~= false, "and the game's HUD comes back")
u:close()

print("measuring itself")
fire(ModCallbacks.MC_POST_NEW_LEVEL) -- a floor change saves the run
frames(2 * 60)
c = assert(socket.connect("127.0.0.1", 8089))
c:send("GET /state HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
head, body = readReply(c)
s = json.decode(body)
check(type(s.perf) == "table" and s.perf.answers and s.perf.avgMs and s.perf.maxMs and s.perf.frameMaxMs
  and s.perf.transport, "the state reports answers, average and worst times, the worst frame and the transport")
local finite = true
for _, k in ipairs({ "renderAvgMs", "renderMaxMs", "drawAvgMs", "drawMaxMs", "updateAvgMs", "updateMaxMs",
  "scanMaxMs", "leftoversMaxMs", "saveMaxMs", "luaKb", "socketsAvgMs", "socketsMaxMs" }) do
  local v = s.perf and s.perf[k]
  if type(v) ~= "number" or v ~= v or v == math.huge or v == -math.huge or v < 0 then finite = false DIAG = k end
end
check(s.perf.saveMaxMs > 0 and s.perf.scanMaxMs > 0, "a save was timed: saveMaxMs and scanMaxMs are above zero")
check(finite and s.perf.luaKb > 0, "the state reports the render, draw, update, scan, leftovers and save times and the Lua memory as finite numbers")
c:close()

print("the game's signals")
local function state()
  local cc = assert(socket.connect("127.0.0.1", 8089))
  cc:send("GET /state HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n")
  local _, b = readReply(cc)
  cc:close()
  return json.decode(b)
end
local before = state().input.mapAt
W.mapPressed = true
frames(1)
local s1 = state()
check(s1.input.mapAt > before, "pressing the Map button moves input.mapAt")
frames(30)
check(state().input.mapAt == s1.input.mapAt, "holding it down counts once")
W.mapPressed = false
frames(1)
W.mapController, W.mapPressed = 3, true -- a pad the player's index doesn't name
frames(1)
W.mapPressed, W.mapController = false, nil
frames(1)
local s2 = state()
check(s2.input.mapAt > s1.input.mapAt, "a press on any controller counts")
check(s2.pauseMenu == false, "not paused: no pause menu")
W.paused = true
frames(20)
check(state().pauseMenu == false, "a short pause (a room change) isn't the pause menu")
frames(40)
check(state().pauseMenu == true, "paused for 3/4 of a second: counted as the pause menu")
W.paused = false
frames(2)
check(state().pauseMenu == false, "unpaused again")

-- T89: pauseScreen is the pause menu, not a boss intro or a floor change
print("the pause screen")
local function pauseFor(n) W.paused = true frames(n) local s = state() W.paused = false frames(2) return s end
local BOSS = 5
local s = pauseFor(60)
check(s.pauseMenu and s.pauseScreen == true, "a plain pause: pause menu and pause screen")
s = state()
check(s.pauseMenu == false and s.pauseScreen == false, "unpaused: both false")
W.roomType = BOSS fire(ModCallbacks.MC_POST_NEW_ROOM)
s = pauseFor(60)
check(s.pauseMenu == true and s.pauseScreen == false, "boss room then pause: the intro, not the menu")
W.roomType = BOSS fire(ModCallbacks.MC_POST_NEW_ROOM) frames(10)
check(pauseFor(60).pauseScreen == false, "boss room, 10 frames, pause: still the intro")
W.roomType = BOSS fire(ModCallbacks.MC_POST_NEW_ROOM) frames(120)
check(pauseFor(60).pauseScreen == true, "boss room, 120 frames, pause: the menu")
W.roomType = 1 fire(ModCallbacks.MC_POST_NEW_ROOM)
check(pauseFor(60).pauseScreen == true, "an ordinary room then pause at once: the menu")
W.playing = "Trapdoor" frames(4)
check(pauseFor(60).pauseScreen == false, "a trapdoor then pause: not the menu")
W.playing = nil frames(4)
W.paused = true frames(20) fire(ModCallbacks.MC_POST_NEW_LEVEL) frames(40)
s = state() W.paused = false frames(2)
check(s.pauseMenu == true and s.pauseScreen == false, "a new floor while paused: not the menu")
frames(120)
check(pauseFor(60).pauseScreen == true, "120 frames after the floor: the menu again")
W.roomType = BOSS fire(ModCallbacks.MC_POST_NEW_ROOM) W.paused = true frames(60)
check(state().pauseScreen == false, "a boss room entered while paused is the game's")
W.paused = false frames(2) W.roomType = nil
-- REPENTOGON's own answer, when the game has it, is used exactly
local g = Game()
g.IsPauseMenuOpen = function() return W.menuOpen end
W.menuOpen = false W.paused = true frames(60)
check(state().pauseMenu == true and state().pauseScreen == false, "REPENTOGON: menu not open, so not the pause screen")
W.menuOpen = true
check(state().pauseScreen == true, "REPENTOGON: menu open")
W.paused = false frames(2)
check(state().pauseScreen == true, "REPENTOGON: follows it exactly, even unpaused")
g.IsPauseMenuOpen = nil W.menuOpen = nil
check(state().pauseScreen == false, "REPENTOGON absent: the rule again")

print("the encoder")
W.playerName = 'Is"aac\\ \n\1'
local cc = assert(socket.connect("127.0.0.1", 8089))
cc:send("GET /state HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n")
local _, text = readReply(cc)
cc:close()
check(text and text:find('"name":"Is\\"aac\\\\ \\n\\u0001"', 1, true),
  "quotes, backslashes, new lines and control characters are escaped")
W.playerName = nil

print("less work when nothing changed (T201)")
u = assert(socket.udp())
u:setsockname("127.0.0.1", 0)
u:settimeout(0)
-- T201: the same app saying hello again forces nothing; the heartbeat covers it
local function afterHeartbeat()
  for _ = 1, 70 do if #datagrams(1) > 0 then return end end
end
u:sendto("hello", "127.0.0.1", 8089)
datagrams(20)
afterHeartbeat()
u:sendto("hello", "127.0.0.1", 8089)
check(#datagrams(5) == 0, "a repeat hello doesn't send an unchanged state again")
u:sendto("hello keep", "127.0.0.1", 8089)
check(#datagrams(6) == 1, "but one that changes \"keep\" is answered within a tenth of a second")
u:sendto("hello", "127.0.0.1", 8089)
check(#datagrams(6) == 1, "and so is the change back")
-- T201: paused, with nothing changed, the state isn't even built until the heartbeat
local builds, lap = 0, Game().GetVictoryLap -- asked once a build
Game().GetVictoryLap = function() builds = builds + 1 return 0 end
local function hellos(n) -- the app keeps saying hello, once a second
  local got = {}
  for i = 1, n do
    if i % 60 == 1 then u:sendto("hello", "127.0.0.1", 8089) end
    for _, d in ipairs(datagrams(1)) do got[#got + 1] = d end
  end
  return got
end
W.paused = true
hellos(60) -- the pause menu is taken for one after 3/4 s
builds = 0
got = hellos(180)
check(builds <= 4 and builds > 0 and #got >= 2, "paused and unchanged: built only for the heartbeat (" .. builds .. " builds in 3 s)")
Options.HUDOffset = 0.5
got = hellos(66)
local last = got[#got] and json.decode(got[#got])
check(last and last.options.hudOffset == 0.5, "a setting changed in the pause menu arrives within the heartbeat")
Options.HUDOffset = 0.0
hellos(66)
afterHeartbeat() -- so the next heartbeat is a second off
do
  local index, backdrop = W.roomIndex, W.backdrop
  W.roomIndex, W.backdrop = 57, 9
  fire(ModCallbacks.MC_POST_NEW_ROOM) -- the game's frame count stands still
  local new = datagrams(6)
  local s2 = new[#new] and json.decode(new[#new])
  check(s2 and s2.room.backdrop == 9, "a new room while paused arrives within a tenth of a second")
  W.roomIndex, W.backdrop = index, backdrop
  fire(ModCallbacks.MC_POST_NEW_ROOM)
end
W.paused = false
Game().GetVictoryLap = lap
hellos(12)

print("the state built in slices (T202)")
do
  local room = Game():GetRoom()
  local plain, builtAt = room.GetBackdropType, {} -- render frames a room part was built on
  room.GetBackdropType = function(...) builtAt[W.render] = true return plain(...) end
  -- run on until the frame count is `step` past a sixth frame, the app saying hello first
  local function upTo(step)
    u:sendto("hello", "127.0.0.1", 8089)
    datagrams(12)
    while W.render % 6 ~= step do datagrams(1) end
  end
  -- what goes out on the next sixth frame
  local function atJoin()
    local got = datagrams(6 - W.render % 6)
    return got[#got]
  end

  W.paused = true
  hellos(60)
  local text
  for i = 1, 130 do
    if i % 60 == 1 then u:sendto("hello", "127.0.0.1", 8089) end
    text = datagrams(1)[1]
    if text then break end
  end
  check(text and W.render % 6 == 0 and builtAt[W.render - 3] and not builtAt[W.render],
    "the parts are built on the frames before the sixth, not on it")
  check(text == SchoolbagFast.encode(SchoolbagBuildState()), "and joined they are the text of a whole build")
  W.paused = false

  upTo(4) -- the room's part is built
  W.roomIndex = 44
  fire(ModCallbacks.MC_POST_NEW_ROOM)
  text = atJoin()
  check(text and json.decode(text).room.index == 44, "a room change between slice and join: no old part is sent")
  W.roomIndex = 45
  fire(ModCallbacks.MC_POST_NEW_ROOM)

  upTo(4)
  local stage = W.stage
  W.stage = stage + 1
  fire(ModCallbacks.MC_POST_NEW_LEVEL)
  text = atJoin()
  local o = text and json.decode(text)
  check(o and o.floor.stage == stage + 1, "a floor change between slice and join: no old part is sent")
  W.stage = stage
  fire(ModCallbacks.MC_POST_NEW_LEVEL)

  upTo(5) -- every part is built
  local coins = Isaac.GetPlayer(0):GetNumCoins()
  W.coins = coins + 7
  u:sendto("hello keep", "127.0.0.1", 8089) -- a changed keep forces a push
  text = atJoin()
  check(text and json.decode(text).players[1].pickups.coins == coins + 7, "a forced push is built whole")
  W.coins = coins
  room.GetBackdropType = plain

  upTo(1)
  local h = assert(socket.connect("127.0.0.1", 8089))
  h:send("GET /health HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n")
  h:settimeout(0)
  local reply, n = nil, 0
  while not reply and n < 12 do
    datagrams(1)
    n = n + 1
    local data, _, partial = h:receive("*a")
    local got = data or partial
    if got and got:find("ok$") then reply = n end
  end
  check(reply and reply <= 6, "a new HTTP client is served within 6 frames (" .. tostring(reply) .. ")")
  h:close()
end
u:close()

print("leaving the run")
local g = assert(socket.udp())
g:setsockname("127.0.0.1", 0)
g:settimeout(0.5)
g:sendto("hello", "127.0.0.1", 8089)
frames(6) -- with an app on UDP, the sockets are asked every sixth frame
while g:settimeout(0) and g:receive() do end
fire(ModCallbacks.MC_POST_GAME_END, true)
g:settimeout(0.5)
local over = g:receive()
local o = over and json.decode(over)
check(o and o.death.gameOver == true and o.mod.saysExit == true, "a game over is sent at once, from a mod that says when the run is left")
g:settimeout(0)
while g:receive() do end
fire(ModCallbacks.MC_PRE_GAME_EXIT, false)
g:settimeout(0.5)
local bye = g:receive()
local last = bye and json.decode(bye)
check(last and last.inRun == false, "the app is told the run is over before the server closes")
g:settimeout(0)
while g:receive() do end
fire(ModCallbacks.MC_POST_PLAYER_INIT or 9, {})
g:settimeout(0.5)
local load = g:receive()
local l = load and json.decode(load)
check(l and l.loading == true and l.inRun == false, "a new run loading is told to the app's last address, before anything renders")
fire(ModCallbacks.MC_PRE_GAME_EXIT, false)
g:close()
print(failures == 0 and "ALL PASSED" or (failures .. " FAILED"))
os.exit(failures == 0 and 0 or 1)

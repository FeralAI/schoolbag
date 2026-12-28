-- Checks that nothing at a run's start holds the game up (mod 0.8.5): the app's words are answered at once and read
-- a slice a frame by the mod's own reader (with wordsId), a request the app hung up on is dropped, the save data is
-- read and written by the mod itself, the game's log is read once, a folder listing that found nothing isn't
-- repeated, and the timings. The game's four string tables are checked too when ../schoolbag-art is there.
-- Usage (from the repo root): lua5.3 tests/check_words.lua   (needs LuaSocket)
-- SCHOOLBAG_MOD=<another main.lua> runs the same against that copy.
local socket = require("socket")
local failures = 0
local function check(cond, msg)
  print((cond and "  ok   " or "  FAIL ") .. msg)
  if not cond then failures = failures + 1 end
end

SchoolbagServer, SchoolbagUdp, SchoolbagHudHidden, SchoolbagStrings, SchoolbagWordsId = nil, nil, nil, nil, nil
dofile("tests/stub_isaac.lua")
local MOD_PATH = os.getenv("SCHOOLBAG_MOD") or "mod/schoolbag/main.lua"
local json = require("json")
-- the mod keeps this table, so its calls are counted (and the loop test slows it down)
local realDecode, realEncode = json.decode, json.encode
local decoded = {} -- every text given to json.decode
local slowness = nil
json.decode = function(s)
  decoded[#decoded + 1] = s
  if slowness then slowness(s) end
  return realDecode(s)
end
W.render = 0
local realEnv = os.getenv

local function load()
  if SchoolbagServer then SchoolbagServer:close() SchoolbagServer = nil end
  if SchoolbagUdp then SchoolbagUdp:close() SchoolbagUdp = nil end
  CALLBACKS = {}
  dofile(MOD_PATH)
end
load()

local function frame()
  W.render = W.render + 1
  if not W.paused then
    W.frame = W.frame + 1
    fire(ModCallbacks.MC_POST_UPDATE)
  end
  fire(ModCallbacks.MC_POST_RENDER)
end
local function frames(n) for _ = 1, n do frame() end end

-- Send a request and leave it: the returned function renders one frame and gives the answer once it's all in.
local function send(method, path, body)
  local c = assert(socket.connect("127.0.0.1", 8089))
  c:settimeout(0)
  local msg = method .. " " .. path .. " HTTP/1.1\r\nHost: 127.0.0.1:8089\r\nConnection: close\r\n"
    .. "Content-Length: " .. #(body or "") .. "\r\n\r\n" .. (body or "")
  local at, buf = 1, ""
  return function()
    if at <= #msg then
      local n, _, p = c:send(msg, at)
      at = (n or p or at - 1) + 1
    end
    frame()
    local data, _, partial = c:receive(65536)
    buf = buf .. (data or partial or "")
    local he = buf:find("\r\n\r\n", 1, true)
    local len = he and tonumber(buf:sub(1, he):lower():match("content%-length:%s*(%d+)"))
    if len and #buf >= he + 3 + len then
      c:close()
      return tonumber(buf:match("^HTTP/1%.1 (%d+)")), buf:sub(he + 4, he + 3 + len)
    end
  end, c
end
local function request(method, path, body)
  local step = send(method, path, body)
  for _ = 1, 400 do
    local status, reply = step()
    if status then return status, reply end
  end
  error("no answer to " .. path)
end
local function state()
  local _, body = request("GET", "/state?hud=keep")
  return realDecode(body)
end
local function held()
  local n = 0
  for _ in pairs(SchoolbagStrings or {}) do n = n + 1 end
  return n
end
local function forget() for k in pairs(SchoolbagStrings) do SchoolbagStrings[k] = nil end end
local function same(a, b)
  if type(a) ~= "table" or type(b) ~= "table" then return a == b end
  for k, v in pairs(a) do if not same(v, b[k]) then return false end end
  for k in pairs(b) do if a[k] == nil then return false end end
  return true
end

-- a body the size of the app's (about 2,800 strings, 106 KB)
local big = {}
for i = 1, 2814 do big["ITEM_" .. i .. "_NAME"] = "Some words " .. i end
local BIG = realEncode(big)

fire(ModCallbacks.MC_POST_GAME_STARTED, false)
frames(3)

print("the loop: a slow json.decode and app 0.8.1's rule")
do
  local clock = 0 -- pretend seconds
  slowness = function(s) if #s > 50000 then clock = clock + 12 end end
  local realFrame = frame
  local worst = 0
  frame = function()
    local before = clock
    clock = clock + 1 / 60
    realFrame()
    worst = math.max(worst, clock - before)
  end
  local posts, answered, strings = 0, false, 0
  while clock < 60 and posts < 6 do
    if strings == 0 or not answered then
      posts = posts + 1
      local step, c = send("POST", "/strings", BIG)
      local from = clock
      answered = false
      while clock - from <= 5 do
        if step() then answered = clock - from <= 5 break end -- a late answer is no answer: the app gave up
      end
      if not answered then c:close() end
    end
    strings = state().strings
    frames(10)
  end
  frame, slowness = realFrame, nil
  check(posts == 1, "the words are sent once (" .. posts .. " sends)")
  check(worst < 1, "and no frame is long (worst " .. string.format("%.2f", worst) .. " s)")
  check(held() == 2814, "all of them arrive: " .. held())
end

print("answered first, read a slice a frame")
forget()
load()
fire(ModCallbacks.MC_POST_GAME_STARTED, false)
frames(3)
check(state().wordsId == nil and state().strings == 0, "no words and no wordsId at first")
decoded = {}
do
  local step = send("POST", "/strings?id=en-0000abcd", BIG)
  local status, body
  for _ = 1, 50 do
    status, body = step()
    if status then break end
  end
  check(status == 200 and body == "ok", "200 ok: " .. tostring(status) .. " " .. tostring(body))
  check(held() == 0, "before any entry is read")
  local before, most, zero, slices, ids, paused = held(), 0, false, 0, true, false
  while held() < 2814 and slices < 500 do
    W.paused = slices > 3 -- it goes on while the game is paused
    local s = state() -- one frame
    paused = paused or W.paused
    local n = held()
    most = math.max(most, n - before)
    before = n
    slices = slices + 1
    zero = zero or s.strings == 0
    if n < 2814 then ids = ids and s.wordsId == "en-0000abcd" end
  end
  W.paused = false
  check(held() == 2814 and slices >= 29 and paused, "all read, also while paused, over " .. slices .. " frames")
  check(most <= 100, "no slice over 100 entries (most " .. most .. ")")
  check(not zero, "strings is never 0 on the way")
  check(ids, "wordsId while they're being read")
  check(state().wordsId == "en-0000abcd" and state().strings == 2814, "and afterwards")
  local words = false
  for _, s in ipairs(decoded) do words = words or #s > 1000 end
  check(not words, "json.decode never sees the words")
  local t = state().timings
  check(t and t.words and t.words.entries == 2814 and t.words.slices >= 29 and t.words.ms >= t.words.worstMs,
    "timings.words: " .. realEncode(t and t.words or {}))
end

print("wordsId")
local function post(path, body)
  local status = request("POST", path, body)
  frames(3)
  return status
end
post("/strings?id=en-0000abcd", '{"ITEM_1_NAME":"changed"}')
check(SchoolbagStrings.ITEM_1_NAME == "Some words 1", "the id already held isn't read again")
post("/strings", '{"ITEM_1_NAME":"changed"}')
check(SchoolbagStrings.ITEM_1_NAME == "changed" and state().wordsId == nil and held() == 2814,
  "a body without an id is read over the others and clears it")
for _, bad in ipairs({ "has_underscore", string.rep("a", 41), "" }) do
  post("/strings?id=de-1", "{}")
  post("/strings?id=" .. bad, '{"A":"b"}')
  check(state().wordsId == nil, "an id that isn't letters, digits and - (at most 40) is ignored: " .. #bad)
end
post("/strings?x=1&id=" .. string.rep("a", 40), '{"A":"b"}')
check(state().wordsId == string.rep("a", 40), "40 characters are taken")
load()
fire(ModCallbacks.MC_POST_GAME_STARTED, false)
frames(3)
check(state().wordsId == string.rep("a", 40) and state().strings == 2815, "kept over a mod reload, with the words")
do
  -- new words replace the ones being read; the run ending doesn't stop the reading
  forget()
  load()
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
  frames(3)
  request("POST", "/strings?id=first", BIG)
  frames(2)
  request("POST", "/strings?id=second", '{"ITEM_2814_NAME":"second","ONLY":"second"}')
  frames(3)
  check(state().wordsId == "second" and SchoolbagStrings.ONLY == "second" and held() < 2814,
    "new words take the place of the ones waiting, keeping those read")
  request("POST", "/strings?id=third", BIG)
  frames(2)
  local had = held()
  fire(ModCallbacks.MC_PRE_GAME_EXIT, false)
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
  frames(60)
  check(had < 2815 and held() == 2815 and state().wordsId == "third", "read on into the next run")
  forget()
  load()
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
  frames(3)
  request("POST", "/strings?id=cut", BIG)
  frames(2)
  load() -- a reload in the middle of the read
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
  frames(3)
  check(state().wordsId == nil and state().strings > 0, "words cut short by a reload leave no id")
end

print("the reader")
local ESCAPED = '\r\n {\t"QUOTE" : "say \\"hi\\" \\\\" ,\n"SLASH":"a\\/b\\\\n","CONTROL":"\\b\\f\\n\\r\\t\\u0001\\u001f",'
  .. ' "UNICODE":"\\u00e9\\u65e5\\ud83d\\ude00 \xc3\xa9","ENDS":"\\\\\\\\","K\\u0041":"key",'
  .. '"NUMBER": -12.5e+2 ,"YES":true,"NO":false,"NOTHING":null,"LIST":["}",{"a":"]"}],"LAST":"}"}  \r\n'
local function reads(body, label)
  forget()
  local status = post("/strings", body)
  for _ = 1, 200 do frame() end
  local want = {}
  for k, v in pairs(realDecode(body)) do if type(v) == "string" then want[k] = v end end
  check(status == 200 and next(want) ~= nil and same(SchoolbagStrings, want), label)
end
reads(ESCAPED, "every escape and white space, values that aren't strings skipped")
check(SchoolbagStrings.QUOTE == 'say "hi" \\' and SchoolbagStrings.KA == "key"
  and SchoolbagStrings.UNICODE == "\xc3\xa9\xe6\x97\xa5\xf0\x9f\x98\x80 \xc3\xa9", "as written")
local art = 0
for _, lang in ipairs({ "en", "de", "ru", "ja" }) do
  local f = io.open("../schoolbag-art/art/strings/" .. lang .. ".json", "rb")
  if f then
    local body = f:read("a")
    f:close()
    art = art + 1
    reads(body, "the game's " .. lang .. " table reads the same as the stub's decoder")
  end
end
if art == 0 then print("  (no ../schoolbag-art: the game's string tables aren't checked)") end

local function problemsAbout()
  local n = 0
  for _, p in ipairs(state().problems) do if p:find("words", 1, true) then n = n + 1 end end
  return n
end
forget()
load()
fire(ModCallbacks.MC_POST_GAME_STARTED, false)
frames(3)
SchoolbagWordsId = nil
check(post("/strings", '{"A":"b"') == 400 and post("/strings", "[1]") == 400 and post("/strings", "") == 400
  and post("/strings", "{") == 400, "cut short, a list, nothing: 400")
check(post("/strings?id=empty", " { } ") == 200 and state().wordsId == "empty" and problemsAbout() == 0 and held() == 0,
  "an empty object ends cleanly")
check(post("/strings?id=junk", "{junk}") == 200 and state().wordsId == nil and problemsAbout() == 1, "junk: no id, one problem")
for i, bad in ipairs({ '{"A":"b","C":"d}', '{"A":"b" "C":"d"}', '{"A":"b",}', '{"A":"b"}}', '{"A":"\\x"}', '{"A":"\\u12"}',
  '{"A":' .. string.rep("[", 5000) .. "}", '{,}', '{"A" "b"}', '{"A":nul}' }) do
  forget()
  check(post("/strings?id=bad" .. i, bad) == 200 and state().wordsId == nil, "stops and drops the id: " .. bad:sub(1, 30))
end
forget()
post("/strings", '{"KEPT":"yes","BROKEN":}')
check(SchoolbagStrings.KEPT == "yes" and problemsAbout() == 1, "what was read is kept; the problem is listed once")

print("a client that hangs up before its answer")
do
  forget()
  SchoolbagWordsId = nil
  load()
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
  frames(3)
  local cmds = {}
  Isaac.ExecuteCommand = function(c) cmds[#cmds + 1] = c end
  W.paused = true
  frames(60)
  local function hangUp(method, path, body)
    local c = assert(socket.connect("127.0.0.1", 8089))
    c:send(method .. " " .. path .. " HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Length: " .. #(body or "")
      .. "\r\n\r\n" .. (body or ""))
    c:close()
    frames(5)
  end
  hangUp("POST", "/strings?id=gone", '{"A":"b"}')
  check(held() == 0, "/strings isn't handled")
  hangUp("POST", "/restart")
  check(#cmds == 0, "/restart isn't handled")
  SchoolbagHudHidden, W.hudSets = false, 0
  hangUp("GET", "/state")
  check(SchoolbagHudHidden == false and W.hudSets == 0, "/state isn't handled (the game's HUD stays)")
  W.paused = false
  Isaac.ExecuteCommand = nil
end

print("the save data")
local C = SchoolbagCollection
local loads, parses = 0, 0
local function counted()
  local realLoadData = MOD.LoadData
  MOD.LoadData = function(self) loads = loads + 1 return realLoadData(self) end
end
-- a run with plenty in it: over 100 items, a bag with contents, leftovers in many rooms
local items = {}
for i = 1, 130 do items[#items + 1] = (i * 7) % 500 + 1 end
W.items = {}
for _, id in ipairs(items) do W.items[id] = 1 end -- held, so the scan keeps them
local rooms = {}
for i = 1, 40 do
  rooms["0:" .. i] = { items = { { id = i }, { blind = true, group = 2 } }, counts = { coins = i % 9 + 1, chests = 1 },
    icons = { coins = 2, chests = 0 }, mimic = i % 3 == 0 or nil }
end
rooms["1:5"] = { items = {}, counts = {}, icons = { ladder = 0 } }
local RUN = { v = 1, seed = "ABCD EFGH", order = { items, { 33 }, {} }, bags = { { items = { 1, 8, 29, 1 }, sure = false },
  false, { items = {}, sure = true } }, left = { stamp = "2:0:0:1234", rooms = rooms },
  forms = { players = { { credit = { { 145, 1, 0 } }, pills = { { 3, 2 } } }, { credit = {}, pills = {} } }, lost = {} },
  smelted = { { 5, 12, 80 }, false }, found = { ["1c"] = "C:\\x \"y\"\n\xc3\xa9\\z.dat", ["2f"] = "b" },
  future = { pi = 3.25, big = 123456789012, no = false, yes = true, empty = {} } }
W.stage, W.stageType = 2, 0
W.smelted = { [5] = true, [12] = true, [80] = true }
local OLD = realEncode(RUN) -- as mod 0.8.4 wrote it
local function continue(text)
  load()
  W.saved = text
  C = SchoolbagCollection
  counted()
  loads, decoded = 0, {}
  fire(ModCallbacks.MC_POST_GAME_STARTED, true)
  frames(2)
  return loads
end
-- the transformation rows come out of the save in no fixed order
local function sorted(d)
  for _, p in ipairs(d.forms and d.forms.players or {}) do
    for _, list in ipairs({ p.credit, p.pills }) do table.sort(list, function(a, b) return a[1] < b[1] end) end
  end
  return d
end
local function exit()
  fire(ModCallbacks.MC_PRE_GAME_EXIT, true)
  return sorted(realDecode(W.saved))
end
check(continue(OLD) == 1 and #decoded == 0, "a continue: one LoadData, one parse, none by the game's decoder")
do
  local s = state()
  check(s.players[1] and #s.players[1].items > 0, "the run is restored")
end
local fromOld = exit()
local newText = W.saved
continue(newText)
local fromNew = exit()
check(same(fromOld, fromNew), "a save by the old writer and by the new one load to the same run")
check(same(fromNew.bags[1], RUN.bags[1]) and same(fromNew.found, RUN.found) and same(fromNew.smelted[1], RUN.smelted[1])
  and same(fromNew.order[1], items), "the bag, the found paths, the smelted trinkets and 130 items")
check(same(realDecode(SchoolbagFast.encode(RUN)), realDecode(OLD)),
  "the new writer and the old give the same data (false entries, empty tables, nested)")
local n = 0
for _ in pairs(fromNew.left.rooms) do n = n + 1 end
check(n == 41, "leftovers in every room: " .. n)
do
  -- the new writer's text is what the old writer would give, once read
  load()
  local parsedByOurs
  W.saved = newText
  counted()
  loads, decoded = 0, {}
  fire(ModCallbacks.MC_POST_GAME_STARTED, true)
  parsedByOurs = #decoded == 0
  check(parsedByOurs and same(sorted(realDecode(newText)), fromNew), "our parser reads it, to what the old reader gives")
  -- the slot changes between runs
  local other = realEncode({ v = 1, seed = "ABCD EFGH", order = { { 999 } }, bags = { false }, found = { ["3c"] = "q" } })
  fire(ModCallbacks.MC_PRE_GAME_EXIT, false)
  W.saved = other
  fire(ModCallbacks.MC_POST_GAME_STARTED, true)
  local d = exit()
  check(d.found["3c"] == "q" and d.found["1c"] == nil, "a slot change between runs reads the other slot's")
  -- a save our parser can't read goes to the game's; one neither can read is left alone until a run is saved
  W.saved = "not json"
  local ok = pcall(fire, ModCallbacks.MC_POST_GAME_STARTED, true)
  check(ok and W.saved == "not json" and #decoded > 0, "unreadable save data: tried with both, not overwritten")
end

print("the game's log")
do
  load()
  C = SchoolbagCollection
  local reads = {}
  local disk = {}
  C.readFrom = function(path, at)
    local d = disk[path]
    if not d then return nil end
    if #d < at then at = 0 end
    reads[#reads + 1] = #d - at
    return d:sub(at + 1), at
  end
  local function line(n) return "[INFO] - Loading PersistentGameData from Steam Cloud: rep+persistentgamedata" .. n .. ".dat.\r\n" end
  disk.log = line(1) .. string.rep("[INFO] - Room 1.2\r\n", 100)
  check(C.readLog("log") == 1 and reads[1] == #disk.log, "the whole log the first time")
  local first = #disk.log
  disk.log = disk.log .. "[INFO] - more\r\n" .. "[INFO] - Loading PersistentGameData from Ste"
  local slot, cloud = C.readLog("log")
  check(slot == 1 and cloud == true and reads[2] == #disk.log - first, "then only what's new")
  disk.log = disk.log .. "am Cloud: rep+persistentgamedata2.dat.\r\n"
  check(C.readLog("log") == 2, "a half-written last line is read next time, and a later slot wins")
  check(C.readLog("log") == 2 and reads[#reads] == 0, "nothing new: the same slot")
  disk.log = line(3)
  check(C.readLog("log") == 3 and reads[#reads] == #disk.log, "a shorter file is read from the start")
  disk.log = "x\n"
  check(C.readLog("log") == nil, "and forgets the old slot")
  disk.log = nil
  check(C.readLog("log") == nil, "no log")
  -- the real reader, on a file
  load()
  C = SchoolbagCollection
  local path = os.tmpname()
  local function write(mode, text) local f = assert(io.open(path, mode)) f:write(text) f:close() end
  write("wb", line(1))
  check(C.readLog(path) == 1 and C.logSeen.at == #line(1), "from a real file")
  write("ab", line(2))
  check(C.readLog(path) == 2 and C.logSeen.at == 2 * #line(1), "appended to")
  write("wb", "x\n")
  check(C.readLog(path) == nil and C.logSeen.at == 2, "replaced by a shorter one")
  os.remove(path)
end

print("listing folders that hold no save")
do
  local calls, disk, now = 0, {}, 1000000
  local DOCS = "C:\\u\\Documents\\My Games\\Binding of Isaac Repentance+\\"
  disk[DOCS .. "log.txt"] = "Loading PersistentGameData from Steam Cloud: rep+persistentgamedata1.dat.\n"
  local function boot()
    load()
    C = SchoolbagCollection
    C.read = function(p) return disk[p] end
    C.readFrom = function(p, at) if disk[p] then return disk[p]:sub(at + 1), at end end
    C.env = function(k) return k == "USERPROFILE" and "C:\\u" or nil end
    C.list = function() calls = calls + 1 return {} end
    C.now = function() return now end
  end
  local function run() calls = 0 C.listed = {} C.load() return calls end -- a new game launch
  W.saved = nil
  boot()
  check(run() > 0 and realDecode(W.saved).noList["1c"].time == now, "listed, found nothing: remembered")
  local listing = C.tried[#C.tried]
  now = now + 6 * 86400
  check(run() == 0 and C.tried[#C.tried]:find("skipped", 1, true), "not again within 7 days, and it says so: " .. C.tried[#C.tried])
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
  fire(ModCallbacks.MC_PRE_GAME_EXIT, true)
  check(realDecode(W.saved).noList["1c"].time == 1000000, "kept through saving a run")
  boot()
  check(run() == 0, "also after a mod reload")
  now = now + 86400
  check(run() > 0 and realDecode(W.saved).noList["1c"].time == now, "again after 7 days")
  local d = realDecode(W.saved)
  d.noList["1c"].version = "0.8.4"
  W.saved = realEncode(d)
  check(run() > 0, "and after the mod's version changes")
  check(listing:find("userdata listing", 1, true) ~= nil, "the listing line")
end

print("timings")
do
  W.saved = nil
  load()
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
  frames(3)
  local t = state().timings
  local s = t and t.start or {}
  check(s.restoreMs and s.serverMs and s.itemsMs and s.logMs and s.saveMs and s.totalMs, "start: " .. realEncode(s))
  check(t.freeze and t.freeze.over == 0, "a freeze entry, nothing over 500 ms")
  W.time = 900
  socket.sleep(0.6)
  frames(2)
  local f = state().timings.freeze
  check(f.longestMs >= 600 and f.modMs < 100 and f.over == 1 and f.atFrames == 900, "a long gap: " .. realEncode(f))
  fire(ModCallbacks.MC_PRE_GAME_EXIT, false)
  socket.sleep(0.6)
  fire(ModCallbacks.MC_POST_GAME_STARTED, false)
  frames(3)
  check(state().timings.freeze.over == 1, "the time between runs isn't a gap")
  local _, watch = request("GET", "/watch")
  check(watch:find('"timings: "', 1, true), "/watch has the line")
end

if SchoolbagServer then SchoolbagServer:close() end
print(failures == 0 and "ALL PASSED" or (failures .. " FAILED"))
os.exit(failures == 0 and 0 or 1)

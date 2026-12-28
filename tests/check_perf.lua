-- Counts what the mod costs the game's thread, with Enhanced Boss Bars loaded (T199): calls to the game's API (the
-- stub's functions) and to the mod's own functions (EBB's included), per second and in the worst single render frame,
-- over one settled second of the game's loop (60 renders, 30 updates, the app saying hello over UDP). Counts only, no
-- times; C functions are left out. Fails when a count is over its ceiling or the boss bars didn't load or draw.
-- Each scene runs in its own process, on a free port in place of 8089.
-- Usage (from the repo root; needs LuaSocket):
--   lua5.3 tests/check_perf.lua          check
--   lua5.3 tests/check_perf.lua print    measure and print the table below (ceilings: measured plus 10%)

-- ceilings: calls a second (api, mod) and in the worst frame (apiFrame, modFrame); "measured" is in the same order
local CEILINGS = {
  quiet  = { api = 11586, mod = 16447, apiFrame = 338, modFrame = 550, measured = { 10900, 15910, 307, 500 } },
  fight  = { api = 14474, mod = 16475, apiFrame = 739, modFrame = 550, measured = { 13526, 15936, 671, 500 } },
  boss   = { api = 27027, mod = 24683, apiFrame = 833, modFrame = 674, measured = { 24938, 23398, 757, 612 } },
  big    = { api = 13089, mod = 16554, apiFrame = 475, modFrame = 553, measured = { 12267, 16008, 431, 502 } },
  paused = { api = 3116, mod = 5993, apiFrame = 152, modFrame = 549, measured = { 2966, 5741, 138, 499 } },
  shop   = { api = 16758, mod = 19419, apiFrame = 534, modFrame = 550, measured = { 15602, 18612, 485, 500 } },
  je     = { api = 22225, mod = 28551, apiFrame = 621, modFrame = 1078, measured = { 20572, 26914, 564, 980 } },
}

local SCENES_ORDER = { "quiet", "fight", "boss", "big", "paused", "shop", "je" }
local COUNTS = { "api", "mod", "apiFrame", "modFrame" }
local SCENES = {
  quiet  = { ents = 40, grid = 135, rooms = 16, items = 30 },
  fight  = { ents = 300, grid = 135, rooms = 16, items = 30 },
  boss   = { ents = 200, grid = 135, rooms = 16, items = 30, boss = true }, -- two bosses
  big    = { ents = 120, grid = 448, rooms = 30, items = 60 },
  paused = { ents = 40, grid = 135, rooms = 16, items = 30, paused = true },
  shop   = { ents = 60, grid = 135, rooms = 16, items = 30, pickups = 30 },
  je     = { ents = 40, grid = 135, rooms = 16, items = 30, je = true },
}

----------------------------------------------------------------------------
-- The parent: a process per scene, then the comparison
----------------------------------------------------------------------------
if arg[1] ~= "scene" then
  local printing = arg[1] == "print"
  local failures, rows = 0, {}
  for _, name in ipairs(SCENES_ORDER) do
    local p = io.popen("lua5.3 " .. arg[0] .. " scene " .. name .. " 2>&1")
    local out = p:read("a")
    local ok = p:close()
    local got = {}
    got[1], got[2], got[3], got[4] = out:match("COUNTS (%d+) (%d+) (%d+) (%d+)")
    if not ok or not got[1] then
      failures = failures + 1
      print("  FAIL " .. name .. ": " .. out)
    elseif printing then
      local cells = {}
      for i, key in ipairs(COUNTS) do cells[i] = string.format("%s = %d", key, (tonumber(got[i]) * 11 + 9) // 10) end
      rows[#rows + 1] = string.format("  %-6s = { %s, measured = { %s } },", name, table.concat(cells, ", "),
        table.concat(got, ", "))
    else
      local ceiling = CEILINGS[name] or {}
      for i, key in ipairs(COUNTS) do
        local n, max = tonumber(got[i]), ceiling[key]
        local good = max ~= nil and n <= max
        if not good then failures = failures + 1 end
        print(string.format("  %s %-6s %-8s %6d (ceiling %s)", good and "ok  " or "FAIL", name, key, n, tostring(max)))
      end
    end
  end
  if printing then print("local CEILINGS = {\n" .. table.concat(rows, "\n") .. "\n}") end
  print(failures == 0 and "check_perf: ok" or ("check_perf: " .. failures .. " failures"))
  os.exit(failures == 0 and 0 or 1)
end

----------------------------------------------------------------------------
-- One scene
----------------------------------------------------------------------------
local scene = arg[2]
local socket = require("socket")

-- the mod times itself: a made-up clock, so the state it sends is the same every run
local ticks = 0
local function clock() ticks = ticks + 1 return ticks * 0.0001 end
socket.gettime, os.clock = clock, clock

-- a free port in place of 8089, so this can't clash with the other checks
local realBind = socket.bind
socket.bind = function(host, port, ...) return realBind(host, port == 8089 and 0 or port, ...) end
do
  local u = socket.udp()
  local methods = getmetatable(u).__index
  local setsockname = methods.setsockname
  methods.setsockname = function(self, host, port) return setsockname(self, host, port == 8089 and 0 or port) end
  u:close()
end

SchoolbagServer, SchoolbagUdp, SchoolbagHudHidden, SchoolbagBossBars = nil, nil, nil, nil
dofile("tests/stub_isaac.lua")
W.render = 0
Isaac.DebugString = function() end
local sc = assert(SCENES[scene], "scene?")
-- the stub, filled out enough for Enhanced Boss Bars to load and draw
local vm = {}
local function V(x, y) return setmetatable({ X = x, Y = y }, vm) end
local function pr(a, b) if type(a) == "number" then a = V(a, a) end if type(b) == "number" then b = V(b, b) end return a, b end
vm.__add = function(a, b) a, b = pr(a, b) return V(a.X + b.X, a.Y + b.Y) end
vm.__sub = function(a, b) a, b = pr(a, b) return V(a.X - b.X, a.Y - b.Y) end
vm.__mul = function(a, b) a, b = pr(a, b) return V(a.X * b.X, a.Y * b.Y) end
vm.__div = function(a, b) a, b = pr(a, b) return V(a.X / b.X, a.Y / b.Y) end
Vector = setmetatable({ Zero = V(0, 0), One = V(1, 1) }, { __call = function(_, x, y) return V(x, y) end })
KColor = function() return {} end
Color = function(r, g, b, a) return { R = r, G = g, B = b, A = a, RO = 0, GO = 0, BO = 0 } end
Options.HUDOffset = 1.0
Isaac.GetScreenWidth = function() return 426.67 end
Isaac.GetScreenHeight = function() return 240 end
Isaac.GetTextWidth = function(s) return #s * 6 end
Isaac.GetTime = function() return W.render * 16 end
Isaac.RenderText, Isaac.RenderScaledText = function() end, function() end
Sprite = function()
  local spr = { Scale = V(1, 1), Color = Color(1, 1, 1, 1), Rotation = 0 }
  for _, n in ipairs({ "Load", "ReplaceSpritesheet", "LoadGraphics", "SetFrame", "SetAnimation", "Render", "Update", "Play", "GetTexel", "SetLayerFrame", "SetOverlayFrame", "Reload" }) do spr[n] = function() end end
  function spr:IsLoaded() return true end
  function spr:GetLayerCount() return 1 end
  function spr:GetDefaultAnimation() return "idle" end
  function spr:GetFrame() return 0 end
  function spr:IsFinished() return false end
  function spr:IsPlaying() return false end
  return spr
end
Font = function() return { Load = function() end, IsLoaded = function() return true end, DrawString = function() end,
  DrawStringScaled = function() end, GetStringWidth = function(_, s) return #s * 5 end } end
local game = Game()
game.ScreenShakeOffset = V(0, 0)
local room, lvl = game:GetRoom(), game:GetLevel()
function room:WorldToScreenPosition() return V(0, 0) end
function room:GetRenderScrollOffset() return V(0, 0) end
function room:GetBossID() return 0 end
room.GetGridSize = function() return sc.grid end
local solid = { GetType = function() return 2 end }
room.GetGridEntity = function(_, i) if i % 4 == 0 then return solid end end
LevelStage = { STAGE4_1 = 8, STAGE4_2 = 9 }
local flags = { FLAG_FRIENDLY = 1 << 29, FLAG_DONT_COUNT_BOSS_HP = 1 << 30 }
EntityFlag = setmetatable(flags, { __index = function(t, k) local n = 1 << (#k % 28) rawset(t, k, n) return n end })
EffectVariant = { ANIMA_CHAIN = 179 }
local realType = type
local typeShim = function(v) if realType(v) == "table" and rawget(v, "isUserdata") then return "userdata" end return realType(v) end
type = typeShim
local ents = {}
for i = 1, sc.ents do
  local boss = sc.boss and i <= 2
  local enemy = boss or i % 10 == 0 -- one in ten is an enemy; the rest are shots and effects, which aren't NPCs
  local npc = { GetBossColorIdx = function() return -1 end, GetChampionColorIdx = function() return -1 end }
  local e = { isUserdata = true, Type = boss and 20 or 2, Variant = 0, SubType = 0, Index = i, hash = i, HitPoints = 200, MaxHitPoints = 300 }
  function e:IsBoss() return boss end
  function e:IsDead() return false end
  function e:Exists() return true end
  function e:HasEntityFlags() return false end
  function e:ToNPC() if enemy then return npc end end
  function e:GetColor() return Color(1, 1, 1, 1) end
  setmetatable(e, { __index = function(_, k)
    if realType(k) == "string" and (k:find("^Is") or k:find("^Has")) then return function() return false end end
    if realType(k) == "string" and k:find("^Get") then return function() return nil end end end })
  ents[i] = e
end
Isaac.GetRoomEntities = function() local o = {} for i = 1, #ents do o[i] = ents[i] end return o end
-- the game counts these itself (in C++), so the stubs answer with a number made now
local bossCount, enemyCount = 0, 0
for _, e in ipairs(ents) do
  if e:IsBoss() then bossCount = bossCount + 1 end
  if e:ToNPC() then enemyCount = enemyCount + 1 end
end
Isaac.CountBosses = function() return bossCount end
Isaac.CountEnemies = function() return enemyCount end
include = function(n) return dofile("mod/schoolbag/" .. n:gsub("%.", "/") .. ".lua") end
StageAPI = nil
REPENTOGON = false
W.items = {}
local n = 0
for id = 1, 200 do if id % 7 ~= 0 and n < sc.items then W.items[id] = 1 n = n + 1 end end
W.collectibles = n
W.identified = {}
for c = 1, 13 do W.identified[c] = c % 2 == 0 end
local list = {}
for i = 0, sc.rooms - 1 do
  local idx = 28 + (i % 8) + 13 * (i // 8)
  if i == 0 then idx = 45 end
  if i > 0 and idx == 45 then idx = 100 end
  list[#list + 1] = { GridIndex = idx, SafeGridIndex = idx, DisplayFlags = 5, VisitedCount = i < 10 and 1 or 0, Clear = i < 10, Data = { Shape = 1, Type = 1, Subtype = 0 }, Flags = 0 }
end
lvl.GetRooms = function() return { Size = #list, Get = function(_, i) return list[i + 1] end } end
lvl.GetRoomByIdx = function(_, idx) for _, d in ipairs(list) do if d.SafeGridIndex == idx then return d end end end
for i = 1, sc.pickups or 0 do W.pickups[i] = { Variant = 20, SubType = 1, Position = { X = 40 + i * 8, Y = 100 }, hash = "p" .. i } end
if sc.je then
  W.playerType = 19
  local P = Isaac.GetPlayer(0)
  local esau = MakePlayer({ hash = "esau", ControllerIndex = 0 })
  function esau:GetPlayerType() return 20 end
  function esau:GetOtherTwin() return P end
  function esau:GetMainTwin() return P end
  W.extra = { esau }
end

-- the boss bars' own sprites drawn, to know they are really running
local bossDraws = 0
do
  local make = Sprite
  Sprite = function()
    local spr = make()
    local path = ""
    function spr:Load(p) path = p end
    function spr:Render() if path:find("schoolbag_ebb", 1, true) then bossDraws = bossDraws + 1 end end
    return spr
  end
end

dofile("mod/schoolbag/main.lua")
fire(ModCallbacks.MC_POST_GAME_STARTED, false)
fire(ModCallbacks.MC_POST_NEW_ROOM)

local port = select(2, assert(SchoolbagUdp, "no UDP socket"):getsockname())
local app = socket.udp()
app:setsockname("127.0.0.1", 0)
app:settimeout(0)
local datagrams = 0

local api, own = 0, 0
local function hook()
  local i = debug.getinfo(2, "Sf")
  if i.what == "C" or i.func == typeShim or i.func == clock then return end
  if i.source:find("schoolbag/", 1, true) then own = own + 1 else api = api + 1 end
end
local k = 0
local function frame(counting)
  k = k + 1
  W.render = W.render + 1
  if k % 60 == 7 then assert(app:sendto("hello", "127.0.0.1", tonumber(port))) end
  api, own = 0, 0
  if counting then debug.sethook(hook, "c") end
  if k % 2 == 0 and not W.paused then W.frame, W.time = W.frame + 1, W.time + 1 fire(ModCallbacks.MC_POST_UPDATE) end
  fire(ModCallbacks.MC_POST_RENDER)
  debug.sethook()
  while app:receive() do datagrams = datagrams + 1 end
end

for _ = 1, 180 do frame() end
if sc.paused then
  W.paused = true
  for _ = 1, 240 do frame() end
end
datagrams, bossDraws = 0, 0
local total = { api = 0, mod = 0, apiFrame = 0, modFrame = 0 }
for _ = 1, 60 do
  frame(true)
  total.api, total.mod = total.api + api, total.mod + own
  total.apiFrame, total.modFrame = math.max(total.apiFrame, api), math.max(total.modFrame, own)
end

local bars = SchoolbagBuildState().bossBars or {}
assert(bars.mode == "ebb" and not bars.error,
  "Enhanced Boss Bars didn't load or draw: " .. tostring(bars.mode) .. " " .. tostring(bars.error))
assert(datagrams > 0, "the app got no state")
assert(W.hudVisible == false, "the game's HUD isn't hidden")
if sc.boss then assert(bossDraws > 0, "no boss bar was drawn") end
print(string.format("COUNTS %d %d %d %d", total.api, total.mod, total.apiFrame, total.modFrame))
os.exit(0)

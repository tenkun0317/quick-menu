[日本語](README_ja.md)

# Quick Menu (Renewed)

A Fabric mod for Minecraft that lets you register commands and keybindings to buttons and execute them quickly from a menu.

**A fork that reconstructs the original created by ImCodist.**

---

## Features

| Feature | Description |
|---------|-------------|
| **Folder navigation** | Organize buttons into folders |
| **Breadcrumb list** | Visual display of folder hierarchy |
| **Search (F key)** | Search button names and execute instantly |
| **Edit mode (E key)** | Add, edit, and delete buttons |
| **Quick reorder** | Ctrl+click in edit mode |
| **Quick delete** | Shift+click in edit mode |
| **Release to execute** | Execute action the moment you release the key |
| **Execution mode** | Per-button mode: run once, run while held, or toggle until pressed again |
| **Import / Export** | Share button layouts via clipboard (JSON + Base64) |
| **Radial menu (R key)** | Open a radial menu of registered actions for fast mouse-driven selection |

---

## Usage

1. **Open menu**: `G` (default) — press again to close
2. **Edit mode**: `E` key or pencil icon
3. **Search**: `F` key or magnifying glass icon
4. **Navigate folders**: Click folder icon
5. **Go back**: Click `Root` in the breadcrumb list
6. **Export**: In edit mode, click `Export` to copy your button layout to the clipboard
7. **Import**: In edit mode, click `Import` to load a layout from the clipboard (mode selectable)
8. **Radial menu**: `R` key (default). Mark actions as radial in the editor to include them, then hold to open and select/release to execute

---

## Configuration

- Buttons per row
- Number of visible rows
- Close on key release
- Close after action execution
- Hide edit icon
- Default import mode (`Ask Each Time` / `Replace All` / `Merge by Name` / `Add Only`)
- **Radial menu**
  - Max items per page (1–16)
  - Display mode (`Static` / `Dynamic`)
  - Radius
  - Dead-zone radius
  - Close on action

---

## Macros (Lua scripts)

Actions can contain **macros** — Lua scripts that combine commands, key presses, waits, and logic into one executable action.

1. In edit mode, add an action and choose **Macro**
2. The macro editor opens with real-time syntax checking and a `▶ Run` button for testing
3. Execute it from a button, keybind, or the radial menu like any other action

### Quick reference (`qm` table)

| Function | Description |
|----------|-------------|
| `qm.cmd(command)` | Run a command (leading `/` optional) |
| `qm.chat(text)` | Send chat (rate-limited by config) |
| `qm.key(keybindName)` | Press a game keybind |
| `qm.print(text)` | Show a local `[QuickMenu]` message |
| `qm.wait(seconds)` / `qm.wait_ticks(ticks)` | Wait (yields the coroutine) |
| `qm.exit()` | End the macro immediately |
| `qm.health()` / `qm.food()` / `qm.xp()` | Player status |
| `qm.x()` / `qm.y()` / `qm.z()` / `qm.pos()` | Coordinates |
| `qm.dimension()` | Current dimension |
| `qm.held_item()` / `qm.item_count(id)` | Held item / item count |
| `qm.key_down(keybindName)` | Is a key held? |
| `qm.run(name, ...)` / `qm.stop(name)` / `qm.running(name)` | Start/stop/query other macros |
| `qm.use_item()` / `qm.attack()` / `qm.jump()` / `qm.drop()` | Right-click use (returns true only on success — false when full / on cooldown; the use is held until it completes, so eating finishes) / attack crosshair target / jump / drop (presses the drop key, default Q) |
| `qm.select_slot(n)` / `qm.equip(id)` | Select hotbar slot (0-8) / find an item, select it — if it is in storage (9-35) it is moved to an empty hotbar slot first (returns the hotbar slot, the storage slot if it could not move, -1 if missing) |
| `qm.set_sneak(b)` / `qm.set_sprint(b)` / `qm.set_fly(b)` | Hold/release sneak, set sprint, toggle creative flight (server may reject) |
| `qm.look_at(x, y, z)` / `qm.yaw()` / `qm.pitch()` / `qm.rotation()` | Face a position / read rotation |
| `qm.velocity()` / `qm.speed()` / `qm.on_ground()` / `qm.max_health()` | Motion vector / speed / grounded / max health |
| `qm.entities(radius?, type?)` | Entities in range as `{id, name, health, x, y, z, distance, is_hostile}` (distance-sorted, max 256). Type like `"minecraft:creeper"` or `"creeper"` |
| `qm.nearest_entity(type?, radius?)` | Nearest matching entity (table or nil) |
| `qm.target_entity()` / `qm.find_entity(name, radius?)` / `qm.players(radius?)` | Crosshair entity / nearest entity whose name or id contains `name` / players in range |
| `qm.target_block()` / `qm.block_below()` | Block under the crosshair / block under the feet (`{id, x, y, z, distance}` or nil) |
| `qm.find_blocks(id, radius?)` | Blocks of `id` within loaded chunks around you (radius ≤ 32, ±24 Y, max 512 results) — ore radar |
| `qm.get_inventory()` | Main inventory as `{id, count, slot}` entries (slot 0-8 = hotbar) |
| `qm.time()` / `qm.is_day()` / `qm.is_raining()` / `qm.is_thundering()` / `qm.biome()` / `qm.light()` | World clock (0-23999) / day check / weather / biome id / light level (0-15) |
| `qm.time_since_hurt()` | Milliseconds since last damage (-1 if none recorded) |
| `qm.air()` / `qm.max_air()` | Remaining breath (drains underwater) / maximum breath (usually 300) |
| `qm.absorption()` / `qm.saturation()` | Absorption hearts (golden apple etc.) / food saturation (0-20) |
| `qm.is_on_fire()` / `qm.is_underwater()` / `qm.is_in_water()` / `qm.is_swimming()` | On fire / eyes submerged / in water (incl. surface) / swimming |
| `qm.is_fall_flying()` / `qm.is_sneaking()` / `qm.is_sprinting()` | Elytra gliding / sneaking / sprinting |
| `qm.is_on_ladder()` / `qm.is_riding()` | Climbing a ladder / vine / riding a vehicle or mob |
| `qm.game_mode()` | Game mode string (`survival` / `creative` / `adventure` / `spectator`) |
| `qm.facing()` / `qm.distance_to(x, y, z)` | Facing (8-way: `south` / `south_west` / … / `north_east`) / distance to coordinates |
| `qm.set_rotation(yaw, pitch)` | Set body rotation directly in degrees (complements `look_at`) |
| `qm.sound(id, pitch?, volume?)` | Play a sound client-side (only you hear it; short ids like `entity.experience_orb.pickup` work). Returns false if the id is unknown |
| `qm.actionbar(text)` | Show text on the action bar (above the hotbar) |
| `qm.item_damage(slot?)` | Durability of a stack as `{damage, max, remaining}` (nil for empty / non-damageable items; slot 0-35, default held) |
| `qm.item_name(slot?)` | Display name of a stack (custom names included) or nil |
| `qm.item_enchants(slot?)` | List of `{id, level}` enchantments, or nil for empty slots |
| `qm.look_at_entity(name?, radius?)` | Face the nearest entity matching `name` (nil = any; id/display-name substring), radius default 32 |
| `qm.attack_entity(name?, radius?)` | Attack the nearest matching entity (radius default 8); the server still validates reach |
| `qm.raycast(maxDistance?)` | What the crosshair sees: `{type="entity"\|"block", entity?, block?, face?}` or nil (blocks up to `maxDistance`, default 32) |
| `qm.use_block()` | Right-click the crosshair block — place the held block, open doors/chests, press buttons (true on success) |
| `qm.mine_block(holdSeconds?)` | Hold the attack key to mine the crosshair block; returns when the target changes (broken) or after `holdSeconds` (default 10) |
| `qm.close_screen()` | Close the open GUI screen (chest etc.) |
| `qm.chat_count()` / `qm.chat_at(i)` / `qm.last_chat()` | Captured chat history (last 64 messages, `{text, sender, time}`) |
| `qm.wait_chat(pattern, timeout?)` | Yield until a chat message matches `pattern` (Java regex, or literal substring); returns the match or nil on timeout |
| `qm.notify(text)` | Show a chat message without the `[QuickMenu]` prefix |
| `qm.ping()` / `qm.tick_count()` / `qm.time_ms()` | Server ping ms / mod tick counter / epoch millis |
| `qm.json_encode(value)` / `qm.json_decode(str)` | Convert Lua tables ↔ JSON strings (handy for `tellraw`) |
| `qm.storage.get(k)` / `.set(k, v)` / `.del(k)` / `.all()` | Persistent key-value store that survives restarts (values are strings) |
| `qm.move_item(from, to)` / `qm.pickup_slot(slot)` | Move/swap inventory slots (0-8 hotbar, 9-35 main; false if the source is empty or the cursor is occupied) / pick a slot's stack onto the cursor (false if nothing happens; both disabled while a container screen is open) |
| `qm.get_cursor()` / `qm.set_cursor(id, count?)` | Read the cursor stack (`{id, count}` or nil) / set it — **client-side only**, the server is not told (overwritten on next sync) |
| `qm.passive(fn)` / `qm.passive(nil)` | Arm a passive condition: the macro auto-starts when `fn()` returns true and auto-stops when it returns false (with a short grace period so it can finish cleanly, e.g. "eat until full"). `nil` disarms. Pressing the button again also disarms; `K` disarms everything. Armed buttons show an amber ◐ badge (green ▶ while running) |

Standard Lua libraries (`math`, `string`, `table`, `coroutine`, ...) are available. Filesystem and OS access (`io`, `os`, `require`, `loadfile`) are removed by the sandbox.

> **Note:** chat messages are captured client-side (last 64). `qm.entities` / `qm.find_blocks` only see loaded chunks and entities — this is detection, not x-ray through walls.

### Examples

```lua
-- Heal when low on health
if qm.health() < 10 then
  qm.cmd("/heal")
  qm.print("Healed")
end

-- Repeat forever: send coordinates every 5 seconds while in the Nether
while true do
  if qm.dimension() == "minecraft:the_nether" then
    qm.cmd("tellraw @a {\"text\":\"" .. qm.pos() .. "\"}")
  end
  qm.wait(5)
end

-- Auto-eat: eat when hungry (equip moves bread from storage to the hotbar automatically)
if qm.food() < 8 then
  local slot = qm.equip("minecraft:bread")
  if slot >= 0 and slot < 9 and qm.use_item() then
    qm.print("Eating bread...")
    qm.wait_ticks(40) -- eating takes ~32 ticks
  end
end

-- Entity radar: face the nearest creeper and attack it
local creeper = qm.nearest_entity("creeper", 16)
if creeper then
  qm.look_at(creeper.x, creeper.y, creeper.z)
  qm.attack()
end

-- Ore radar: count diamonds nearby and report via tellraw
local diamonds = qm.find_blocks("diamond_ore", 12)
if #diamonds > 0 then
  qm.cmd("tellraw @s " .. qm.json_encode({text = "Diamonds nearby: " .. #diamonds, color = "aqua"}))
end

-- Respond to chat: wait for a message containing "help" (10 s timeout)
local msg = qm.wait_chat("help", 10)
if msg then
  qm.chat("You said: " .. msg.text)
end

-- Passive auto-eat: arm a condition; the macro auto-starts whenever
-- food drops below 8, eats bread (with retries) and auto-stops when food recovers
qm.passive(function() return qm.food() < 8 end)
if qm.food() < 8 then
  for attempt = 1, 3 do
    local slot = qm.equip("minecraft:bread")
    if slot < 0 or slot >= 9 then break end
    qm.wait_ticks(1)
    if qm.use_item() then
      qm.wait_ticks(40) -- let the eating finish; when food recovers the passive auto-stops this macro (chat notice)
      break
    end
    qm.wait_ticks(10)
  end
end

-- Inventory tidy-up: move the stack in slot 20 onto hotbar slot 0
qm.move_item(20, 0)
```

> **Tip:** With the `While Held` / `Toggle` execution modes, a macro runs once per pass. To repeat it, put a wait/loop inside the script itself (e.g. `qm.wait(1)`).

### Safety

- Instruction limit per tick slice (config: `macroMaxStepsPerTick`) — prevents freezes from infinite loops
- Max run time (config: `macroMaxRunSeconds`, default `0` = unlimited) — set a value to force-stop macros with a chat warning
- Emergency stop key (default `K`) stops all running macros **and disarms all passive conditions**
- Chat messages are rate-limited (config: `chatCooldownSeconds`)

---

## Technical Specs

- **Dependencies**: Fabric Loader, Fabric API, Fabric Language Kotlin
- **Recommended**: YACL, ModMenu
- **Language**: Kotlin
- **Data storage**: JSON (Global)
- **License**: GPL-3.0

---

## Links

- [Modrinth](https://modrinth.com/mod/quick-menu-renewed)
- [Repository](https://github.com/tenkun0317/quick-menu)
- [Report Issues](https://github.com/tenkun0317/quick-menu/issues)

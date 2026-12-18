package xyz.inorganic.quickmenu.macros

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.luaj.vm2.LuaValue
import xyz.inorganic.quickmenu.macros.lua.BlockInfo
import xyz.inorganic.quickmenu.macros.lua.ChatEntry
import xyz.inorganic.quickmenu.macros.lua.EnchantInfo
import xyz.inorganic.quickmenu.macros.lua.EntityInfo
import xyz.inorganic.quickmenu.macros.lua.InventoryEntry
import xyz.inorganic.quickmenu.macros.lua.ItemDamageInfo
import xyz.inorganic.quickmenu.macros.lua.LuaApi
import xyz.inorganic.quickmenu.macros.lua.RaycastInfo
import xyz.inorganic.quickmenu.macros.lua.LuaMacroInstance
import xyz.inorganic.quickmenu.macros.lua.MacroCompiler

open class RecordingApi : LuaApi {
    val calls = mutableListOf<String>()

    private var cooldown = 0L

    private val storage = mutableMapOf<String, String>()

    fun setChatCooldown(ticks: Long) {
        cooldown = ticks
    }

    override fun cmd(command: String) { calls.add("cmd:$command") }
    override fun chat(message: String) { calls.add("chat:$message") }
    override fun key(translationKey: String) { calls.add("key:$translationKey") }
    override fun print(text: String) { calls.add("print:$text") }
    override fun run(name: String, args: List<String>): Boolean {
        calls.add("run:$name:${args.joinToString(",")}")
        return name == "known"
    }

    override fun stop(name: String?) { calls.add("stop:${name ?: "all"}") }
    override fun isRunning(name: String): Boolean = name == "running_one"
    override fun health(): Double = 12.5
    override fun food(): Int = 17
    override fun xpLevel(): Int = 42
    override fun x(): Double = 1.5
    override fun y(): Double = -64.0
    override fun z(): Double = 3.25
    override fun dimension(): String = "minecraft:the_nether"
    override fun heldItem(): String = "minecraft:diamond"
    override fun itemCount(itemId: String): Int = if (itemId.endsWith("diamond")) 5 else 0
    override fun keyDown(translationKey: String): Boolean = translationKey == "key.sneak"

    override fun chatCooldownRemainingTicks(): Long {
        if (cooldown > 0) cooldown--
        return cooldown
    }

    override fun storageGet(key: String): String? = storage[key]

    override fun storageSet(key: String, value: String) {
        storage[key] = value
    }

    override fun storageDelete(key: String) {
        storage.remove(key)
    }

    override fun storageAll(): Map<String, String> = storage.toMap()
}

class ChatRecordingApi(
    private val entries: List<ChatEntry>,
    private val revealAfterCalls: Int = 0
) : RecordingApi() {
    private var countCalls = 0

    override fun chatCount(): Int {
        countCalls++
        return if (countCalls > revealAfterCalls) entries.size else 0
    }

    override fun chatAt(index: Int): ChatEntry? = entries.getOrNull(index)
}

class LuaMacroTest {

    private fun run(script: String, api: LuaApi = RecordingApi(), args: List<String> = emptyList()): LuaMacroInstance {
        val (instance, error) = MacroCompiler.newInstance("test", script, api, args, instructionBudget = 50_000)
        assertNull(error, "compile error: ${error?.message}")
        var guard = 0
        while (instance!!.alive && guard++ < 10_000) {
            instance.step()
        }
        assertTrue(guard < 10_000, "macro did not terminate")
        return instance!!
    }

    private fun RecordingApi.assertCalls(vararg expected: String) {
        assertEquals(expected.toList(), calls.toList())
    }

    @Test
    fun `basic statements are recorded in order`() {
        val api = RecordingApi()
        val instance = run(
            """
            qm.cmd("/give @s diamond 1")
            qm.chat("hello")
            qm.key("key.forward")
            qm.print("done")
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
        api.assertCalls("cmd:/give @s diamond 1", "chat:hello", "key:key.forward", "print:done")
    }

    @Test
    fun `return ends the script`() {
        val api = RecordingApi()
        run("qm.print('a')\ndo return end\nqm.print('b')", api)
        api.assertCalls("print:a")
    }

    @Test
    fun `loops and functions work`() {
        val api = RecordingApi()
        run(
            """
            local function spam(n)
              for i = 1, n do qm.print(i) end
            end
            spam(3)
            """.trimIndent(),
            api
        )
        api.assertCalls("print:1", "print:2", "print:3")
    }

    @Test
    fun `string math and table libraries are available`() {
        val instance = run(
            """
            assert(#tostring(123) == 3)
            assert(math.floor(1.5) == 1)
            assert(math.sqrt(16) == 4)
            local t = {3, 1, 2}
            table.sort(t)
            assert(t[1] == 1 and t[3] == 3)
            assert(string.format("%d", 7) == "7")
            """
        )
        assertNull(instance.error)
    }

    @Test
    fun `pcall catches user errors`() {
        val api = RecordingApi()
        run(
            """
            local ok, err = pcall(function() error("boom") end)
            assert(ok == false)
            qm.print("survived")
            """.trimIndent(),
            api
        )
        api.assertCalls("print:survived")
    }

    @Test
    fun `run arguments are exposed via args table`() {
        val api = RecordingApi()
        run("qm.print('arg=' .. args[1] .. ',' .. args[2])", api, listOf("a", "b"))
        api.assertCalls("print:arg=a,b")
    }

    @Test
    fun `qm run calls the api and returns its result`() {
        val api = RecordingApi()
        val instance = run("assert(qm.run('known') == true)\nassert(qm.run('unknown', 'x', 'y') == false)", api)
        assertNull(instance.error)
        api.assertCalls("run:known:", "run:unknown:x,y")
    }

    @Test
    fun `wait yields for the right number of ticks`() {
        val api = RecordingApi()
        val (instance, error) = MacroCompiler.newInstance("test", "qm.wait(0.5)", api)
        assertNull(error)
        instance!!.step()
        assertEquals(10, instance.waitRemaining)
        for (i in 1..10) instance.step()
        assertTrue(instance.alive)
        instance.step()
        assertFalse(instance.alive)
        assertNull(instance.error)
    }

    @Test
    fun `wait_ticks works`() {
        val api = RecordingApi()
        val (instance, error) = MacroCompiler.newInstance("test", "qm.wait_ticks(7)", api)
        assertNull(error)
        instance!!.step()
        assertEquals(7, instance.waitRemaining)
    }

    @Test
    fun `exit stops immediately`() {
        val api = RecordingApi()
        val instance = run("qm.exit()\nqm.print('never')", api)
        assertFalse(instance.alive)
        assertNull(instance.error)
        api.assertCalls()
    }

    @Test
    fun `state queries return api values`() {
        val api = RecordingApi()
        val instance = run(
            """
            assert(qm.health() == 12.5)
            assert(qm.food() == 17)
            assert(qm.xp() == 42)
            assert(qm.x() == 1.5 and qm.y() == -64.0 and qm.z() == 3.25)
            assert(qm.pos() == "1.5 -64.0 3.25")
            assert(qm.dimension() == "minecraft:the_nether")
            assert(qm.held_item() == "minecraft:diamond")
            assert(qm.item_count("minecraft:diamond") == 5)
            assert(qm.key_down("key.sneak") == true)
            assert(qm.key_down("key.jump") == false)
            assert(qm.running("running_one") == true)
            assert(qm.running("other") == false)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
    }

    @Test
    fun `stop is forwarded`() {
        val api = RecordingApi()
        run("qm.stop('autofish')\nqm.stop()", api)
        api.assertCalls("stop:autofish", "stop:all")
    }

    @Test
    fun `chat waits during cooldown`() {
        val api = RecordingApi()
        api.setChatCooldown(3)
        val instance = run("qm.chat('hello')", api)
        assertNull(instance.error)
        api.assertCalls("chat:hello")
        assertTrue(instance.waitRemaining >= 0)
    }

    @Test
    fun `dangerous libraries are removed`() {
        val instance = run(
            """
            assert(os == nil)
            assert(io == nil)
            assert(require == nil)
            assert(loadfile == nil)
            assert(dofile == nil)
            """
        )
        assertNull(instance.error)
    }

    @Test
    fun `print is redirected away from stdout`() {
        val api = RecordingApi()
        run("print('via print')", api)
        api.assertCalls("print:via print")
    }

    @Test
    fun `syntax errors are reported with line numbers`() {
        val errors = MacroCompiler.checkSyntax("qm.print('ok')\nthis is not lua")
        assertEquals(1, errors.size)
        assertEquals(2, errors[0].line)
    }

    @Test
    fun `runtime errors are captured with line numbers`() {
        val (instance, error) = MacroCompiler.newInstance("test", "qm.print('ok')\nlocal t = nil\nprint(t.field)", RecordingApi())
        assertNull(error)
        var guard = 0
        while (instance!!.alive && guard++ < 1000) instance.step()
        val err = instance.error
        assertTrue(err != null, "expected runtime error")
        assertEquals(3, err!!.line)
        assertTrue(err.message.contains("attempt to index", ignoreCase = true), err.message)
    }

    @Test
    fun `undefined function call is an error not a crash`() {
        val (instance, error) = MacroCompiler.newInstance("test", "no_such_function()", RecordingApi())
        assertNull(error)
        var guard = 0
        while (instance!!.alive && guard++ < 1000) instance.step()
        assertTrue(instance.error != null)
    }

    @Test
    fun `infinite loop is killed by instruction limit`() {
        val api = RecordingApi()
        val (instance, error) = MacroCompiler.newInstance("test", "while true do end", api, instructionBudget = 10_000)
        assertNull(error)
        var guard = 0
        while (instance!!.alive && guard++ < 1000) instance.step()
        assertFalse(instance.alive)
        assertTrue(instance.error != null, "expected instruction limit error")
        assertTrue(instance.error!!.message.contains("instruction limit"), instance.error!!.message)
    }

    @Test
    fun `loop with wait is not killed by instruction limit`() {
        val api = RecordingApi()
        val script = """
            for i = 1, 20 do
              qm.print(i)
              qm.wait_ticks(1)
            end
        """.trimIndent()
        val (instance, error) = MacroCompiler.newInstance("test", script, api, instructionBudget = 1_000)
        assertNull(error)
        var guard = 0
        while (instance!!.alive && guard++ < 10_000) instance.step()
        assertFalse(instance.alive)
        assertNull(instance.error)
        assertEquals(20, api.calls.size)
    }

    @Test
    fun `preview line uses the first comment or line`() {
        assertEquals("heal me", MacroCompiler.previewLine("-- heal me\nqm.chat('hi')"))
        assertEquals("qm.chat('hi')", MacroCompiler.previewLine("qm.chat('hi')"))
        assertEquals("…", MacroCompiler.previewLine("  \n "))
        assertEquals("this line is exactly trained to excee…", MacroCompiler.previewLine("this line is exactly trained to exceed forty characters"))
    }

    @Test
    fun `wait_chat matches an incoming message`() {
        val api = ChatRecordingApi(
            listOf(ChatEntry("hello world", "Steve", 0L)),
            revealAfterCalls = 3
        )
        val instance = run(
            """
            local m = qm.wait_chat("hello")
            assert(m ~= nil)
            assert(m.text == "hello world")
            assert(m.sender == "Steve")
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
    }

    @Test
    fun `wait_chat times out after the given seconds`() {
        val api = ChatRecordingApi(emptyList())
        val instance = run(
            """
            assert(qm.wait_chat("never", 0.5) == nil)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
    }

    @Test
    fun `wait_chat skips non-matching messages`() {
        val api = ChatRecordingApi(listOf(ChatEntry("foo", "A", 0L)))
        val instance = run(
            """
            assert(qm.wait_chat("bar", 0.2) == nil)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
    }

    @Test
    fun `last_chat and chat_at expose captured messages`() {
        val api = ChatRecordingApi(
            listOf(
                ChatEntry("first", "A", 1L),
                ChatEntry("second", "B", 2L)
            )
        )
        val instance = run(
            """
            assert(qm.chat_count() == 2)
            assert(qm.last_chat().text == "second")
            assert(qm.chat_at(1).sender == "B")
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
    }

    @Test
    fun `json_encode encodes lua values`() {
        val instance = run(
            """
            local s = qm.json_encode({n = 42, ok = true, items = {1, 2, 3}, name = "steve"})
            assert(s:find('"n":42'), s)
            assert(s:find('"ok":true'), s)
            -- [ ] は Lua パターンの文字クラスなのでプレーン探索にする
            assert(s:find('"items":[1,2,3]', 1, true), s)
            assert(s:find('"name":"steve"'), s)
            """.trimIndent()
        )
        assertNull(instance.error)
    }

    @Test
    fun `json_decode decodes objects and arrays`() {
        val instance = run(
            """
            local t = qm.json_decode('{"a":1,"b":[true,"x"],"c":null}')
            assert(t.a == 1)
            assert(t.b[1] == true)
            assert(t.b[2] == "x")
            assert(#t.b == 2)
            assert(t.c == nil)
            """.trimIndent()
        )
        assertNull(instance.error)
    }

    @Test
    fun `json_decode invalid input is an error`() {
        val (instance, error) = MacroCompiler.newInstance("test", "qm.json_decode('{\"a\":}')", RecordingApi())
        assertNull(error)
        var guard = 0
        while (instance!!.alive && guard++ < 100) instance.step()
        assertTrue(instance.error != null)
        assertTrue(instance.error!!.message.contains("invalid JSON", ignoreCase = true), instance.error!!.message)
    }

    @Test
    fun `storage get set delete and all`() {
        val api = RecordingApi()
        val instance = run(
            """
            qm.storage.set("k", "v")
            qm.storage.set("n", "42")
            assert(qm.storage.get("k") == "v")
            assert(qm.storage.get("missing") == nil)
            local all = qm.storage.all()
            assert(all.k == "v" and all.n == "42")
            qm.storage.del("k")
            assert(qm.storage.get("k") == nil)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
    }

    @Test
    fun `detection functions return empty defaults`() {
        val instance = run(
            """
            assert(next(qm.entities()) == nil)
            assert(qm.target_entity() == nil)
            assert(qm.target_block() == nil)
            assert(qm.block_below() == nil)
            assert(next(qm.players()) == nil)
            assert(qm.time() == 0)
            assert(qm.is_day() == true)
            """.trimIndent()
        )
        assertNull(instance.error)
    }

    @Test
    fun `move_item and pickup_slot are routed to the api`() {
        val api = InventoryRecordingApi()
        val instance = run(
            """
            assert(qm.move_item(2, 5) == true)
            assert(qm.pickup_slot(3) == true)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
        api.assertCalls("move:2->5", "pickup:3")
    }

    @Test
    fun `get_cursor returns the carried stack`() {
        val api = InventoryRecordingApi()
        api.cursor = InventoryEntry("minecraft:bread", 3, -1)
        val instance = run(
            """
            local c = qm.get_cursor()
            assert(c ~= nil)
            assert(c.id == "minecraft:bread")
            assert(c.count == 3)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
    }

    @Test
    fun `get_cursor returns nil when the cursor is empty`() {
        val api = InventoryRecordingApi()
        val instance = run(
            """
            assert(qm.get_cursor() == nil)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
    }

    @Test
    fun `set_cursor passes item id and count`() {
        val api = InventoryRecordingApi()
        val instance = run(
            """
            assert(qm.set_cursor("minecraft:stone") == true)
            assert(qm.set_cursor("minecraft:stone", 10) == true)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
        api.assertCalls("setcursor:minecraft:stone:1", "setcursor:minecraft:stone:10")
    }

    @Test
    fun `passive registers the condition function`() {
        val api = InventoryRecordingApi()
        val instance = run(
            """
            qm.passive(function() return qm.food() < 8 end)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
        assertEquals(1, api.passiveCalls.size)
        assertTrue(api.passiveCalls[0]!!.isfunction())
    }

    @Test
    fun `passive with nil or no argument disarms`() {
        val api = InventoryRecordingApi()
        val instance = run(
            """
            qm.passive(function() return true end)
            qm.passive(nil)
            qm.passive()
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
        assertEquals(3, api.passiveCalls.size)
        assertTrue(api.passiveCalls[0]!!.isfunction())
        assertTrue(api.passiveCalls[1]!!.isnil())
        assertTrue(api.passiveCalls[2]!!.isnil())
    }

    @Test
    fun `player state getters return api values`() {
        val api = PlayerStateApi()
        val instance = run(
            """
            assert(qm.air() == 120)
            assert(qm.max_air() == 300)
            assert(qm.absorption() == 4.0)
            assert(qm.saturation() == 2.5)
            assert(qm.is_on_fire() == true)
            assert(qm.is_underwater() == false)
            assert(qm.is_in_water() == true)
            assert(qm.is_swimming() == false)
            assert(qm.is_fall_flying() == true)
            assert(qm.is_sneaking() == false)
            assert(qm.is_sprinting() == true)
            assert(qm.is_on_ladder() == false)
            assert(qm.is_riding() == true)
            assert(qm.game_mode() == "creative")
            assert(qm.facing() == "north_west")
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
    }

    @Test
    fun `distance_to routes coordinates and returns the api value`() {
        val api = PlayerStateApi()
        val instance = run("assert(qm.distance_to(1.0, 2.0, 3.0) == 9.5)", api)
        assertNull(instance.error)
        api.assertCalls("distance_to:1.0,2.0,3.0")
    }

    @Test
    fun `set_rotation routes yaw and pitch`() {
        val api = PlayerStateApi()
        val instance = run("qm.set_rotation(90.0, -45.0)", api)
        assertNull(instance.error)
        api.assertCalls("set_rotation:90.0,-45.0")
    }

    @Test
    fun `facing_from_yaw maps yaw to 8 directions`() {
        assertEquals("south", ClientLuaApi.facingFromYaw(0f))
        assertEquals("south_west", ClientLuaApi.facingFromYaw(45f))
        assertEquals("west", ClientLuaApi.facingFromYaw(90f))
        assertEquals("north_west", ClientLuaApi.facingFromYaw(135f))
        assertEquals("north", ClientLuaApi.facingFromYaw(180f))
        assertEquals("north_east", ClientLuaApi.facingFromYaw(225f))
        assertEquals("east", ClientLuaApi.facingFromYaw(270f))
        assertEquals("south_east", ClientLuaApi.facingFromYaw(315f))
        assertEquals("east", ClientLuaApi.facingFromYaw(-90f))
        assertEquals("south", ClientLuaApi.facingFromYaw(360f))
        assertEquals("south", ClientLuaApi.facingFromYaw(720f))
    }

    @Test
    fun `sound uses default pitch and volume`() {
        val api = AlertItemApi()
        val instance = run("assert(qm.sound(\"entity.experience_orb.pickup\") == true)", api)
        assertNull(instance.error)
        api.assertCalls("sound:entity.experience_orb.pickup,1.0,1.0")
    }

    @Test
    fun `sound forwards pitch and volume and reports failure`() {
        val api = AlertItemApi()
        api.soundResult = false
        val instance = run("assert(qm.sound(\"note.block.harp\", 1.5, 0.5) == false)", api)
        assertNull(instance.error)
        api.assertCalls("sound:note.block.harp,1.5,0.5")
    }

    @Test
    fun `actionbar forwards the text`() {
        val api = AlertItemApi()
        val instance = run("qm.actionbar(\"hello\")", api)
        assertNull(instance.error)
        api.assertCalls("actionbar:hello")
    }

    @Test
    fun `item_damage reads the held stack by default`() {
        val api = AlertItemApi()
        val instance = run(
            """
            local d = qm.item_damage()
            assert(d.damage == 100 and d.max == 250 and d.remaining == 150)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
        api.assertCalls("item_damage:held")
    }

    @Test
    fun `item_damage returns nil for non-damageable items`() {
        val api = AlertItemApi()
        api.damage = null
        val instance = run("assert(qm.item_damage(5) == nil)", api)
        assertNull(instance.error)
        api.assertCalls("item_damage:5")
    }

    @Test
    fun `item_name returns nil for empty slots`() {
        val api = AlertItemApi()
        api.name = null
        val instance = run("assert(qm.item_name(0) == nil)", api)
        assertNull(instance.error)
        api.assertCalls("item_name:0")
    }

    @Test
    fun `item_enchants returns a list of id and level`() {
        val api = AlertItemApi()
        val instance = run(
            """
            local e = qm.item_enchants()
            assert(#e == 2)
            assert(e[1].id == "minecraft:sharpness" and e[1].level == 5)
            assert(e[2].id == "minecraft:unbreaking" and e[2].level == 3)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
        api.assertCalls("item_enchants:held")
    }

    @Test
    fun `look_at_entity defaults to any entity within 32 blocks`() {
        val api = CombatApi()
        val instance = run("assert(qm.look_at_entity() == true)", api)
        assertNull(instance.error)
        api.assertCalls("look_at_entity:any,32.0")
    }

    @Test
    fun `look_at_entity forwards name and radius`() {
        val api = CombatApi()
        api.lookResult = false
        val instance = run("assert(qm.look_at_entity(\"creeper\", 10.0) == false)", api)
        assertNull(instance.error)
        api.assertCalls("look_at_entity:creeper,10.0")
    }

    @Test
    fun `attack_entity defaults to 8 block radius`() {
        val api = CombatApi()
        val instance = run("assert(qm.attack_entity(\"zombie\") == true)", api)
        assertNull(instance.error)
        api.assertCalls("attack_entity:zombie,8.0")
    }

    @Test
    fun `raycast returns block hit with face`() {
        val api = CombatApi()
        val instance = run(
            """
            local hit = qm.raycast(16.0)
            assert(hit.type == "block")
            assert(hit.block.id == "minecraft:stone")
            assert(hit.block.x == 1 and hit.face == "up")
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
        api.assertCalls("raycast:16.0")
    }

    @Test
    fun `raycast defaults to 32 blocks and returns nil on miss`() {
        val api = CombatApi()
        api.raycastResult = null
        val instance = run("assert(qm.raycast() == nil)", api)
        assertNull(instance.error)
        api.assertCalls("raycast:32.0")
    }

    @Test
    fun `raycast entity hit exposes entity fields`() {
        val api = CombatApi()
        api.raycastResult = RaycastInfo(
            type = "entity",
            entity = EntityInfo("minecraft:zombie", "Zombie", 18.0, 1.0, 2.0, 3.0, 5.0, true),
            block = null,
            face = ""
        )
        val instance = run(
            """
            local hit = qm.raycast()
            assert(hit.type == "entity")
            assert(hit.entity.name == "Zombie" and hit.entity.is_hostile == true)
            """.trimIndent(),
            api
        )
        assertNull(instance.error)
        api.assertCalls("raycast:32.0")
    }

    @Test
    fun `use_block routes to the api`() {
        val api = BlockOpsApi()
        val instance = run("assert(qm.use_block() == true)", api)
        assertNull(instance.error)
        api.assertCalls("use_block")
    }

    @Test
    fun `mine_block does nothing without a target`() {
        val api = BlockOpsApi()
        api.targetScript = listOf(null)
        val instance = run("assert(qm.mine_block() == false)", api)
        assertNull(instance.error)
        api.assertCalls()
    }

    @Test
    fun `mine_block holds the attack key until the target changes`() {
        val api = BlockOpsApi()
        val stone = BlockInfo("minecraft:stone", 1, 2, 3, 4.0)
        api.targetScript = listOf(stone, stone, stone, null)
        val instance = run("assert(qm.mine_block(5.0) == true)", api)
        assertNull(instance.error)
        assertEquals(listOf("attack_held:true", "attack_held:false"), api.calls.toList())
    }

    @Test
    fun `mine_block releases the attack key on timeout`() {
        val api = BlockOpsApi()
        val stone = BlockInfo("minecraft:stone", 1, 2, 3, 4.0)
        api.targetScript = listOf(stone)
        val instance = run("assert(qm.mine_block(0.05) == true)", api) // 0.05 秒 → 1 tick
        assertNull(instance.error)
        assertEquals(listOf("attack_held:true", "attack_held:false"), api.calls.toList())
    }

    @Test
    fun `close_screen routes to the api`() {
        val api = BlockOpsApi()
        val instance = run("qm.close_screen()", api)
        assertNull(instance.error)
        api.assertCalls("close_screen")
    }
}

open class PlayerStateApi : RecordingApi() {
    override fun air(): Int = 120
    override fun maxAir(): Int = 300
    override fun absorption(): Double = 4.0
    override fun saturation(): Double = 2.5
    override fun isOnFire(): Boolean = true
    override fun isUnderwater(): Boolean = false
    override fun isInWater(): Boolean = true
    override fun isSwimming(): Boolean = false
    override fun isFallFlying(): Boolean = true
    override fun isSneaking(): Boolean = false
    override fun isSprinting(): Boolean = true
    override fun isOnLadder(): Boolean = false
    override fun isRiding(): Boolean = true
    override fun gameMode(): String = "creative"
    override fun facing(): String = "north_west"
    override fun distanceTo(x: Double, y: Double, z: Double): Double {
        calls.add("distance_to:$x,$y,$z")
        return 9.5
    }
    override fun setRotation(yaw: Float, pitch: Float) {
        calls.add("set_rotation:$yaw,$pitch")
    }
}

open class AlertItemApi : RecordingApi() {
    var soundResult: Boolean = true
    var damage: ItemDamageInfo? = ItemDamageInfo(100, 250, 150)
    var name: String? = "Diamond Sword"
    var enchants: List<EnchantInfo>? = listOf(
        EnchantInfo("minecraft:sharpness", 5),
        EnchantInfo("minecraft:unbreaking", 3)
    )

    override fun sound(soundId: String, pitch: Double, volume: Double): Boolean {
        calls.add("sound:$soundId,$pitch,$volume")
        return soundResult
    }

    override fun actionbar(text: String) {
        calls.add("actionbar:$text")
    }

    override fun itemDamage(slot: Int?): ItemDamageInfo? {
        calls.add("item_damage:${slot ?: "held"}")
        return damage
    }

    override fun itemName(slot: Int?): String? {
        calls.add("item_name:${slot ?: "held"}")
        return name
    }

    override fun itemEnchants(slot: Int?): List<EnchantInfo>? {
        calls.add("item_enchants:${slot ?: "held"}")
        return enchants
    }
}

open class CombatApi : RecordingApi() {
    var lookResult: Boolean = true
    var attackResult: Boolean = true
    var raycastResult: RaycastInfo? = RaycastInfo(
        type = "block",
        entity = null,
        block = BlockInfo("minecraft:stone", 1, 2, 3, 4.5),
        face = "up"
    )

    override fun lookAtEntity(name: String?, radius: Double): Boolean {
        calls.add("look_at_entity:${name ?: "any"},$radius")
        return lookResult
    }

    override fun attackEntity(name: String?, radius: Double): Boolean {
        calls.add("attack_entity:${name ?: "any"},$radius")
        return attackResult
    }

    override fun raycast(maxDistance: Double): RaycastInfo? {
        calls.add("raycast:$maxDistance")
        return raycastResult
    }
}

open class BlockOpsApi : RecordingApi() {
    var useResult: Boolean = true

    var targetScript: List<BlockInfo?> = listOf(BlockInfo("minecraft:stone", 1, 2, 3, 4.0))
    private var targetIndex = 0

    override fun useBlock(): Boolean {
        calls.add("use_block")
        return useResult
    }

    override fun setAttackHeld(held: Boolean) {
        calls.add("attack_held:$held")
    }

    override fun closeScreen() {
        calls.add("close_screen")
    }

    override fun targetBlock(): BlockInfo? {
        val block = targetScript[targetIndex.coerceAtMost(targetScript.size - 1)]
        targetIndex++
        return block
    }
}

open class InventoryRecordingApi : RecordingApi() {
    val passiveCalls = mutableListOf<LuaValue?>()

    var cursor: InventoryEntry? = null

    override fun moveItem(fromSlot: Int, toSlot: Int): Boolean {
        calls.add("move:$fromSlot->$toSlot")
        return true
    }

    override fun pickupSlot(slot: Int): Boolean {
        calls.add("pickup:$slot")
        return slot in 0..35
    }

    override fun cursorItem(): InventoryEntry? = cursor

    override fun setCursor(itemId: String, count: Int): Boolean {
        calls.add("setcursor:$itemId:$count")
        return true
    }

    override fun passive(condition: LuaValue?) {
        passiveCalls.add(condition)
    }
}

package xyz.inorganic.quickmenu.macros.lua

import org.luaj.vm2.Globals
import org.luaj.vm2.LuaError
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.Varargs
import org.luaj.vm2.lib.DebugLib
import org.luaj.vm2.lib.OneArgFunction
import org.luaj.vm2.lib.VarArgFunction
import org.luaj.vm2.lib.ZeroArgFunction
import org.luaj.vm2.lib.jse.JsePlatform

object LuaSandbox {

    internal val EXIT_MARKER: LuaTable = LuaValue.tableOf(
        arrayOf(LuaValue.valueOf("__qm_exit"), LuaValue.TRUE)
    )

    class InstructionLimiter(private val budget: Int) : DebugLib() {
        private var count = 0

        fun reset() {
            count = 0
        }

        override fun onInstruction(pc: Int, v: Varargs?, i: Int) {
            count++
            if (count > budget) {
                throw LuaError("instruction limit exceeded ($budget instructions per slice)")
            }
        }
    }

    fun createGlobals(api: LuaApi, args: List<String> = emptyList(), instructionBudget: Int = 100_000): Globals {
        val globals = JsePlatform.standardGlobals()

        val limiter = InstructionLimiter(instructionBudget)
        globals.load(limiter)

        for (name in listOf("io", "os", "require", "loadfile", "dofile", "luajava", "package")) {
            globals.set(name, LuaValue.NIL)
        }

        globals.set("print", object : OneArgFunction() {
            override fun call(arg: LuaValue): LuaValue {
                api.print(arg.checkjstring())
                return LuaValue.NONE
            }
        })

        globals.set("args", LuaValue.listOf(args.map { LuaValue.valueOf(it) }.toTypedArray()))
        globals.set("qm", buildQmTable(globals, api))
        return globals
    }

    private fun buildQmTable(globals: Globals, api: LuaApi): LuaTable {
        fun str(value: LuaValue): String = value.checkjstring()

        fun oneArg(body: (LuaValue) -> LuaValue): LuaValue = object : OneArgFunction() {
            override fun call(arg: LuaValue): LuaValue = body(arg)
        }

        fun zeroArg(body: () -> LuaValue): LuaValue = object : ZeroArgFunction() {
            override fun call(): LuaValue = body()
        }

        fun optNumber(value: LuaValue?, default: Double): Double =
            if (value == null || value.isnil()) default else value.checknumber().todouble()

        fun optString(value: LuaValue?): String? =
            if (value == null || value.isnil()) null else value.checkjstring()

        fun entityTable(info: EntityInfo): LuaTable {
            val t = LuaTable()
            t.set("id", LuaValue.valueOf(info.id))
            t.set("name", LuaValue.valueOf(info.name))
            t.set("health", LuaValue.valueOf(info.health))
            t.set("x", LuaValue.valueOf(info.x))
            t.set("y", LuaValue.valueOf(info.y))
            t.set("z", LuaValue.valueOf(info.z))
            t.set("distance", LuaValue.valueOf(info.distance))
            t.set("is_hostile", LuaValue.valueOf(info.isHostile))
            return t
        }

        fun blockTable(info: BlockInfo): LuaTable {
            val t = LuaTable()
            t.set("id", LuaValue.valueOf(info.id))
            t.set("x", LuaValue.valueOf(info.x))
            t.set("y", LuaValue.valueOf(info.y))
            t.set("z", LuaValue.valueOf(info.z))
            t.set("distance", LuaValue.valueOf(info.distance))
            return t
        }

        fun inventoryTable(entries: List<InventoryEntry>): LuaTable {
            val t = LuaTable()
            entries.forEachIndexed { i, e ->
                val item = LuaTable()
                item.set("id", LuaValue.valueOf(e.id))
                item.set("count", LuaValue.valueOf(e.count))
                item.set("slot", LuaValue.valueOf(e.slot))
                t.set(LuaValue.valueOf(i + 1), item)
            }
            return t
        }

        fun chatTable(entry: ChatEntry): LuaTable {
            val t = LuaTable()
            t.set("text", LuaValue.valueOf(entry.text))
            t.set("sender", LuaValue.valueOf(entry.sender))
            t.set("time", LuaValue.valueOf(entry.timestampMillis.toDouble()))
            return t
        }

        fun vecTable(info: Vec3Info): LuaTable {
            val t = LuaTable()
            t.set("x", LuaValue.valueOf(info.x))
            t.set("y", LuaValue.valueOf(info.y))
            t.set("z", LuaValue.valueOf(info.z))
            return t
        }

        fun raycastTable(info: RaycastInfo): LuaTable {
            val t = LuaTable()
            t.set("type", LuaValue.valueOf(info.type))
            info.entity?.let { t.set("entity", entityTable(it)) }
            info.block?.let { t.set("block", blockTable(it)) }
            if (info.face.isNotEmpty()) t.set("face", LuaValue.valueOf(info.face))
            return t
        }

        val pairs = mutableListOf(
            "cmd" to oneArg { api.cmd(str(it)); LuaValue.NONE },
            "chat" to oneArg { message ->
                while (true) {
                    val wait = api.chatCooldownRemainingTicks()
                    if (wait <= 0) break
                    globals.yield(LuaValue.valueOf(wait.toDouble()))
                }
                api.chat(str(message))
                LuaValue.NONE
            },
            "key" to oneArg { api.key(str(it)); LuaValue.NONE },
            "print" to oneArg { api.print(str(it)); LuaValue.NONE },
            "notify" to oneArg { api.notify(str(it)); LuaValue.NONE },
            "wait" to oneArg { arg ->
                val seconds = arg.checknumber("wait").todouble()
                val ticks = Math.round(seconds * 20.0)
                if (ticks > 0) globals.yield(LuaValue.valueOf(ticks.toDouble()))
                LuaValue.NONE
            },
            "wait_ticks" to oneArg { arg ->
                val ticks = arg.checklong()
                if (ticks > 0) globals.yield(LuaValue.valueOf(ticks.toDouble()))
                LuaValue.NONE
            },
            "exit" to zeroArg {
                globals.yield(EXIT_MARKER)
                LuaValue.NONE
            },
            "run" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val name = args.arg1().checkjstring()
                    val rest = (2..args.narg()).map { args.arg(it).tojstring() }
                    return LuaValue.valueOf(api.run(name, rest))
                }
            },
            "stop" to oneArg { arg ->
                api.stop(if (arg.isnil()) null else arg.checkjstring())
                LuaValue.NONE
            },
            "running" to oneArg { LuaValue.valueOf(api.isRunning(str(it))) },
            "health" to zeroArg { LuaValue.valueOf(api.health()) },
            "max_health" to zeroArg { LuaValue.valueOf(api.maxHealth()) },
            "food" to zeroArg { LuaValue.valueOf(api.food()) },
            "xp" to zeroArg { LuaValue.valueOf(api.xpLevel()) },
            "x" to zeroArg { LuaValue.valueOf(api.x()) },
            "y" to zeroArg { LuaValue.valueOf(api.y()) },
            "z" to zeroArg { LuaValue.valueOf(api.z()) },
            "pos" to zeroArg { LuaValue.valueOf("${api.x()} ${api.y()} ${api.z()}") },
            "dimension" to zeroArg { LuaValue.valueOf(api.dimension()) },
            "held_item" to zeroArg { LuaValue.valueOf(api.heldItem()) },
            "item_count" to oneArg { LuaValue.valueOf(api.itemCount(str(it))) },
            "get_inventory" to zeroArg { inventoryTable(api.inventoryEntries()) },
            "key_down" to oneArg { LuaValue.valueOf(api.keyDown(str(it))) },

            "use_item" to zeroArg { LuaValue.valueOf(api.useItem()) },
            "attack" to zeroArg { LuaValue.valueOf(api.attack()) },
            "select_slot" to oneArg { LuaValue.valueOf(api.selectSlot(arg0Slot(it))) },
            "equip" to oneArg { LuaValue.valueOf(api.equip(str(it))) },
            "drop" to zeroArg { LuaValue.valueOf(api.drop()) },
            "jump" to zeroArg { LuaValue.valueOf(api.jump()) },
            "set_sneak" to oneArg { api.setSneak(it.toboolean()); LuaValue.NONE },
            "set_sprint" to oneArg { api.setSprint(it.toboolean()); LuaValue.NONE },
            "set_fly" to oneArg { LuaValue.valueOf(api.setFly(it.toboolean())) },
            "look_at" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    api.lookAt(args.arg(1).checknumber().todouble(), args.arg(2).checknumber().todouble(), args.arg(3).checknumber().todouble())
                    return LuaValue.NONE
                }
            },
            "yaw" to zeroArg { LuaValue.valueOf(api.yaw().toDouble()) },
            "pitch" to zeroArg { LuaValue.valueOf(api.pitch().toDouble()) },
            "rotation" to zeroArg {
                val t = LuaTable()
                t.set("yaw", LuaValue.valueOf(api.yaw().toDouble()))
                t.set("pitch", LuaValue.valueOf(api.pitch().toDouble()))
                t
            },

            "entities" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val radius = optNumber(args.arg(1), 16.0)
                    val type = optString(args.arg(2))
                    val list = LuaTable()
                    api.entities(radius, type).forEachIndexed { i, e -> list.set(LuaValue.valueOf(i + 1), entityTable(e)) }
                    return list
                }
            },
            "nearest_entity" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val type = optString(args.arg(1))
                    val radius = optNumber(args.arg(2), 32.0)
                    val info = api.nearestEntity(type, radius) ?: return LuaValue.NIL
                    return entityTable(info)
                }
            },
            "target_entity" to zeroArg {
                val info = api.targetEntity() ?: return@zeroArg LuaValue.NIL
                entityTable(info)
            },
            "find_entity" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val name = args.arg(1).checkjstring()
                    val radius = optNumber(args.arg(2), 64.0)
                    val info = api.findEntityByName(name, radius) ?: return LuaValue.NIL
                    return entityTable(info)
                }
            },
            "players" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val radius = optNumber(args.arg(1), 64.0)
                    val list = LuaTable()
                    api.players(radius).forEachIndexed { i, e -> list.set(LuaValue.valueOf(i + 1), entityTable(e)) }
                    return list
                }
            },
            "target_block" to zeroArg {
                val info = api.targetBlock() ?: return@zeroArg LuaValue.NIL
                blockTable(info)
            },
            "find_blocks" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val id = args.arg(1).checkjstring()
                    val radius = optNumber(args.arg(2), 8.0).toInt()
                    val list = LuaTable()
                    api.findBlocks(id, radius).forEachIndexed { i, b -> list.set(LuaValue.valueOf(i + 1), blockTable(b)) }
                    return list
                }
            },
            "block_below" to zeroArg {
                val info = api.blockBelow() ?: return@zeroArg LuaValue.NIL
                blockTable(info)
            },

            "time" to zeroArg { LuaValue.valueOf(api.dayTime().toDouble()) },
            "is_day" to zeroArg { LuaValue.valueOf(api.dayTime() in 0L..11999L) },
            "is_raining" to zeroArg { LuaValue.valueOf(api.isRaining()) },
            "is_thundering" to zeroArg { LuaValue.valueOf(api.isThundering()) },
            "biome" to zeroArg { LuaValue.valueOf(api.biome()) },
            "light" to zeroArg { LuaValue.valueOf(api.lightLevel()) },

            "velocity" to zeroArg {
                val info = api.velocity() ?: return@zeroArg LuaValue.NIL
                vecTable(info)
            },
            "speed" to zeroArg { LuaValue.valueOf(api.speed()) },
            "on_ground" to zeroArg { LuaValue.valueOf(api.onGround()) },
            "time_since_hurt" to zeroArg { LuaValue.valueOf(api.timeSinceHurtMillis().toDouble()) },

            "air" to zeroArg { LuaValue.valueOf(api.air()) },
            "max_air" to zeroArg { LuaValue.valueOf(api.maxAir()) },
            "absorption" to zeroArg { LuaValue.valueOf(api.absorption()) },
            "saturation" to zeroArg { LuaValue.valueOf(api.saturation()) },
            "is_on_fire" to zeroArg { LuaValue.valueOf(api.isOnFire()) },
            "is_underwater" to zeroArg { LuaValue.valueOf(api.isUnderwater()) },
            "is_in_water" to zeroArg { LuaValue.valueOf(api.isInWater()) },
            "is_swimming" to zeroArg { LuaValue.valueOf(api.isSwimming()) },
            "is_fall_flying" to zeroArg { LuaValue.valueOf(api.isFallFlying()) },
            "is_sneaking" to zeroArg { LuaValue.valueOf(api.isSneaking()) },
            "is_sprinting" to zeroArg { LuaValue.valueOf(api.isSprinting()) },
            "is_on_ladder" to zeroArg { LuaValue.valueOf(api.isOnLadder()) },
            "is_riding" to zeroArg { LuaValue.valueOf(api.isRiding()) },
            "game_mode" to zeroArg { LuaValue.valueOf(api.gameMode()) },
            "facing" to zeroArg { LuaValue.valueOf(api.facing()) },
            "distance_to" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    return LuaValue.valueOf(api.distanceTo(
                        args.arg(1).checknumber().todouble(),
                        args.arg(2).checknumber().todouble(),
                        args.arg(3).checknumber().todouble()
                    ))
                }
            },
            "set_rotation" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    api.setRotation(
                        args.arg(1).checknumber().todouble().toFloat(),
                        args.arg(2).checknumber().todouble().toFloat()
                    )
                    return LuaValue.NONE
                }
            },

            "sound" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    return LuaValue.valueOf(api.sound(
                        args.arg(1).checkjstring(),
                        optNumber(args.arg(2), 1.0),
                        optNumber(args.arg(3), 1.0)
                    ))
                }
            },
            "actionbar" to oneArg { api.actionbar(str(it)); LuaValue.NONE },
            "item_damage" to oneArg { arg ->
                val slot = if (arg.isnil()) null else arg.checkint()
                val info = api.itemDamage(slot) ?: return@oneArg LuaValue.NIL
                val t = LuaTable()
                t.set("damage", LuaValue.valueOf(info.damage))
                t.set("max", LuaValue.valueOf(info.max))
                t.set("remaining", LuaValue.valueOf(info.remaining))
                t
            },
            "item_name" to oneArg { arg ->
                val slot = if (arg.isnil()) null else arg.checkint()
                val name = api.itemName(slot) ?: return@oneArg LuaValue.NIL
                LuaValue.valueOf(name)
            },
            "item_enchants" to oneArg { arg ->
                val slot = if (arg.isnil()) null else arg.checkint()
                val enchants = api.itemEnchants(slot) ?: return@oneArg LuaValue.NIL
                val list = LuaTable()
                enchants.forEachIndexed { i, e ->
                    val t = LuaTable()
                    t.set("id", LuaValue.valueOf(e.id))
                    t.set("level", LuaValue.valueOf(e.level))
                    list.set(i + 1, t)
                }
                list
            },

            "look_at_entity" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    return LuaValue.valueOf(api.lookAtEntity(optString(args.arg(1)), optNumber(args.arg(2), 32.0)))
                }
            },
            "attack_entity" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    return LuaValue.valueOf(api.attackEntity(optString(args.arg(1)), optNumber(args.arg(2), 8.0)))
                }
            },
            "raycast" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val info = api.raycast(optNumber(args.arg(1), 32.0)) ?: return LuaValue.NIL
                    return raycastTable(info)
                }
            },

            "use_block" to zeroArg { LuaValue.valueOf(api.useBlock()) },
            "mine_block" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val before = api.targetBlock() ?: return LuaValue.valueOf(false)
                    val holdSeconds = optNumber(args.arg(1), 10.0).coerceIn(0.05, 60.0)
                    val maxTicks = Math.round(holdSeconds * 20.0).coerceAtLeast(1L)
                    api.setAttackHeld(true)
                    try {
                        var waited = 0L
                        while (waited < maxTicks) {
                            globals.yield(LuaValue.valueOf(1.0))
                            waited++
                            val now = api.targetBlock()
                            if (now == null || now.x != before.x || now.y != before.y || now.z != before.z) break
                        }
                    } finally {
                        api.setAttackHeld(false)
                    }
                    return LuaValue.valueOf(true)
                }
            },
            "close_screen" to zeroArg { api.closeScreen(); LuaValue.NONE },

            "chat_count" to zeroArg { LuaValue.valueOf(api.chatCount()) },
            "chat_at" to oneArg { arg ->
                val info = api.chatAt(arg.checkint()) ?: return@oneArg LuaValue.NIL
                chatTable(info)
            },
            "last_chat" to zeroArg {
                val count = api.chatCount()
                if (count <= 0) return@zeroArg LuaValue.NIL
                val info = api.chatAt(count - 1) ?: return@zeroArg LuaValue.NIL
                chatTable(info)
            },
            "wait_chat" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val pattern = args.arg(1).checkjstring()
                    val timeoutSeconds = optNumber(args.arg(2), -1.0)
                    val maxTicks = if (timeoutSeconds > 0) Math.round(timeoutSeconds * 20.0) else -1L
                    val regex = try {
                        Regex(pattern)
                    } catch (e: Exception) {
                        null
                    }
                    var start = api.chatCount()
                    var waited = 0L
                    while (true) {
                        val count = api.chatCount()
                        if (count > start) {
                            for (i in start until count) {
                                val entry = api.chatAt(i) ?: continue
                                val matched = if (regex != null) {
                                    regex.containsMatchIn(entry.text)
                                } else {
                                    entry.text.contains(pattern)
                                }
                                if (matched) return chatTable(entry)
                            }
                            start = count
                        }
                        if (maxTicks >= 0 && waited >= maxTicks) return LuaValue.NIL
                        globals.yield(LuaValue.valueOf(1.0))
                        waited++
                    }
                    @Suppress("UNREACHABLE_CODE")
                    LuaValue.NIL
                }
            },

            "ping" to zeroArg { LuaValue.valueOf(api.pingMs()) },
            "tick_count" to zeroArg { LuaValue.valueOf(api.tickCount().toDouble()) },
            "time_ms" to zeroArg { LuaValue.valueOf(System.currentTimeMillis().toDouble()) },

            "json_encode" to oneArg { LuaValue.valueOf(JsonConverter.encode(JsonConverter.luaToJava(it))) },
            "json_decode" to oneArg { JsonConverter.javaToLua(JsonConverter.decode(str(it))) },

            "move_item" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    return LuaValue.valueOf(api.moveItem(args.arg(1).checkint(), args.arg(2).checkint()))
                }
            },
            "pickup_slot" to oneArg { LuaValue.valueOf(api.pickupSlot(it.checkint())) },
            "get_cursor" to zeroArg {
                val info = api.cursorItem() ?: return@zeroArg LuaValue.NIL
                val item = LuaTable()
                item.set("id", LuaValue.valueOf(info.id))
                item.set("count", LuaValue.valueOf(info.count))
                item
            },
            "set_cursor" to object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue {
                    val id = args.arg(1).checkjstring()
                    val count = if (args.narg() >= 2) args.arg(2).checkint() else 1
                    return LuaValue.valueOf(api.setCursor(id, count))
                }
            },

            "passive" to oneArg { api.passive(it); LuaValue.NONE },
        )

        val flat = mutableListOf<LuaValue>()
        for ((k, v) in pairs) {
            flat.add(LuaValue.valueOf(k))
            flat.add(v)
        }
        val qm = LuaValue.tableOf(flat.toTypedArray())

        val storage = LuaTable()
        storage.set("get", oneArg {
            val value = api.storageGet(str(it)) ?: return@oneArg LuaValue.NIL
            LuaValue.valueOf(value)
        })
        storage.set("set", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue {
                api.storageSet(args.arg(1).checkjstring(), args.arg(2).tojstring())
                return LuaValue.NONE
            }
        })
        storage.set("del", oneArg { api.storageDelete(str(it)); LuaValue.NONE })
        storage.set("all", zeroArg {
            val t = LuaTable()
            for ((k, v) in api.storageAll()) {
                t.set(LuaValue.valueOf(k), LuaValue.valueOf(v))
            }
            t
        })
        qm.set("storage", storage)

        return qm
    }

    private fun arg0Slot(value: LuaValue): Int = value.checkint()
}

package xyz.inorganic.quickmenu.macros.lua

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import org.luaj.vm2.LuaError
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import kotlin.math.abs

object JsonConverter {
    private val GSON = Gson()

    fun encode(value: Any?): String = GSON.toJson(value)

    fun decode(json: String): Any? {
        val element = try {
            JsonParser.parseString(json)
        } catch (e: Exception) {
            throw LuaError("invalid JSON: ${e.message}")
        }
        return fromJson(element)
    }

    private fun fromJson(element: JsonElement): Any? = when {
        element.isJsonNull -> null
        element.isJsonPrimitive -> {
            val primitive = element.asJsonPrimitive
            when {
                primitive.isBoolean -> primitive.asBoolean
                primitive.isNumber -> primitive.asDouble
                else -> primitive.asString
            }
        }
        element.isJsonArray -> element.asJsonArray.map { fromJson(it) }
        element.isJsonObject -> element.asJsonObject.entrySet().associate { (k, v) -> k to fromJson(v) }
        else -> null
    }

    fun luaToJava(value: LuaValue): Any? = when {
        value.isnil() -> null
        value.isboolean() -> value.toboolean()
        value.isnumber() -> {
            val d = value.todouble()
            if (abs(d) < 1e15 && d == Math.floor(d) && !d.isInfinite()) d.toLong() else d
        }
        value.isstring() -> value.tojstring()
        value.istable() -> luaTableToJava(value.checktable())
        else -> throw LuaError("cannot convert ${value.typename()} to JSON")
    }

    private fun luaTableToJava(table: LuaTable): Any? {
        val entries = mutableListOf<Pair<LuaValue, LuaValue>>()
        var k: LuaValue = LuaValue.NIL
        while (true) {
            val pair = table.next(k)
            if (pair.arg1().isnil()) break
            val key = pair.arg1()
            entries.add(key to pair.arg(2))
            k = key
        }
        val allArrayIndices = entries.isNotEmpty() && entries.all { (k, _) ->
            k.isnumber() && k.toint() >= 1 && k.todouble() == k.toint().toDouble()
        }
        if (allArrayIndices) {
            val maxIndex = entries.maxOf { it.first.toint() }
            if (maxIndex == entries.size) {
                return entries.sortedBy { it.first.toint() }.map { luaToJava(it.second) }
            }
        }
        return entries.associate { (k, v) -> k.tojstring() to luaToJava(v) }
    }

    fun javaToLua(value: Any?): LuaValue = when (value) {
        null -> LuaValue.NIL
        is Boolean -> LuaValue.valueOf(value)
        is Number -> LuaValue.valueOf(value.toDouble())
        is String -> LuaValue.valueOf(value)
        is Map<*, *> -> {
            val table = LuaTable()
            for ((k, v) in value) {
                table.set(LuaValue.valueOf(k.toString()), javaToLua(v))
            }
            table
        }
        is List<*> -> {
            val table = LuaTable()
            value.forEachIndexed { i, v -> table.set(LuaValue.valueOf(i + 1), javaToLua(v)) }
            table
        }
        else -> LuaValue.valueOf(value.toString())
    }
}

package xyz.inorganic.quickmenu.macros.lua

data class EntityInfo(
    val id: String,
    val name: String,
    val health: Double,
    val x: Double,
    val y: Double,
    val z: Double,
    val distance: Double,
    val isHostile: Boolean = false
)

data class BlockInfo(
    val id: String,
    val x: Int,
    val y: Int,
    val z: Int,
    val distance: Double
)

data class RaycastInfo(
    val type: String,
    val entity: EntityInfo?,
    val block: BlockInfo?,
    val face: String
)

data class InventoryEntry(
    val id: String,
    val count: Int,
    val slot: Int
)

data class ChatEntry(
    val text: String,
    val sender: String,
    val timestampMillis: Long
)

data class Vec3Info(val x: Double, val y: Double, val z: Double)

data class ItemDamageInfo(
    val damage: Int,
    val max: Int,
    val remaining: Int
)

data class EnchantInfo(
    val id: String,
    val level: Int
)

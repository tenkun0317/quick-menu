package xyz.inorganic.quickmenu.macros.lua

import org.luaj.vm2.LuaValue

interface LuaApi {
    fun cmd(command: String)
    fun chat(message: String)
    fun key(translationKey: String)
    fun print(text: String)

    fun run(name: String, args: List<String>): Boolean
    fun stop(name: String?)
    fun isRunning(name: String): Boolean

    fun health(): Double
    fun food(): Int
    fun xpLevel(): Int
    fun x(): Double
    fun y(): Double
    fun z(): Double
    fun dimension(): String
    fun heldItem(): String
    fun itemCount(itemId: String): Int
    fun keyDown(translationKey: String): Boolean

    fun chatCooldownRemainingTicks(): Long

    fun useItem(): Boolean = false

    fun attack(): Boolean = false

    fun selectSlot(slot: Int): Boolean = false

    fun equip(itemId: String): Int = -1

    fun drop(): Boolean = false

    fun jump(): Boolean = false

    fun setSneak(on: Boolean) {}

    fun setSprint(on: Boolean) {}

    fun setFly(on: Boolean): Boolean = false

    fun lookAt(x: Double, y: Double, z: Double) {}

    fun yaw(): Float = 0f
    fun pitch(): Float = 0f

    fun entities(radius: Double, typeFilter: String?): List<EntityInfo> = emptyList()

    fun nearestEntity(typeFilter: String?, radius: Double): EntityInfo? = null

    fun targetEntity(): EntityInfo? = null

    fun findEntityByName(name: String, radius: Double): EntityInfo? = null

    fun players(radius: Double): List<EntityInfo> = emptyList()

    fun targetBlock(): BlockInfo? = null

    fun findBlocks(blockId: String, radius: Int): List<BlockInfo> = emptyList()

    fun blockBelow(): BlockInfo? = null

    fun inventoryEntries(): List<InventoryEntry> = emptyList()

    fun dayTime(): Long = 0

    fun isRaining(): Boolean = false
    fun isThundering(): Boolean = false

    fun biome(): String = ""

    fun lightLevel(): Int = 0

    fun maxHealth(): Double = 0.0

    fun velocity(): Vec3Info? = null

    fun speed(): Double = 0.0

    fun onGround(): Boolean = false

    fun timeSinceHurtMillis(): Long = -1

    fun air(): Int = 0

    fun maxAir(): Int = 0

    fun absorption(): Double = 0.0

    fun saturation(): Double = 0.0

    fun isOnFire(): Boolean = false

    fun isUnderwater(): Boolean = false

    fun isInWater(): Boolean = false

    fun isSwimming(): Boolean = false

    fun isFallFlying(): Boolean = false

    fun isSneaking(): Boolean = false

    fun isSprinting(): Boolean = false

    fun isOnLadder(): Boolean = false

    fun isRiding(): Boolean = false

    fun gameMode(): String = ""

    fun facing(): String = ""

    fun distanceTo(x: Double, y: Double, z: Double): Double = 0.0

    fun setRotation(yaw: Float, pitch: Float) {}

    fun sound(soundId: String, pitch: Double = 1.0, volume: Double = 1.0): Boolean = false

    fun actionbar(text: String) {}

    fun itemDamage(slot: Int?): ItemDamageInfo? = null

    fun itemName(slot: Int?): String? = null

    fun itemEnchants(slot: Int?): List<EnchantInfo>? = null

    fun lookAtEntity(name: String?, radius: Double): Boolean = false

    fun attackEntity(name: String?, radius: Double): Boolean = false

    fun raycast(maxDistance: Double): RaycastInfo? = null

    fun useBlock(): Boolean = false

    fun setAttackHeld(held: Boolean) {}

    fun closeScreen() {}

    fun chatCount(): Int = 0

    fun chatAt(index: Int): ChatEntry? = null

    fun pingMs(): Int = -1

    fun tickCount(): Long = 0

    fun notify(text: String) {}

    fun storageGet(key: String): String? = null
    fun storageSet(key: String, value: String) {}
    fun storageDelete(key: String) {}

    fun storageAll(): Map<String, String> = emptyMap()

    fun moveItem(fromSlot: Int, toSlot: Int): Boolean = false

    fun pickupSlot(slot: Int): Boolean = false

    fun cursorItem(): InventoryEntry? = null

    fun setCursor(itemId: String, count: Int): Boolean = false

    fun passive(condition: LuaValue?) {}
}

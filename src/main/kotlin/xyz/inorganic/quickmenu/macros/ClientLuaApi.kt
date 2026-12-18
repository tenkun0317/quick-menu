package xyz.inorganic.quickmenu.macros

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.MultiPlayerGameMode
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvent
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import org.luaj.vm2.LuaValue
import xyz.inorganic.quickmenu.QuickMenu
import xyz.inorganic.quickmenu.macros.lua.BlockInfo
import xyz.inorganic.quickmenu.macros.lua.ChatEntry
import xyz.inorganic.quickmenu.macros.lua.EnchantInfo
import xyz.inorganic.quickmenu.macros.lua.EntityInfo
import xyz.inorganic.quickmenu.macros.lua.InventoryEntry
import xyz.inorganic.quickmenu.macros.lua.ItemDamageInfo
import xyz.inorganic.quickmenu.macros.lua.LuaApi
import xyz.inorganic.quickmenu.macros.lua.RaycastInfo
import xyz.inorganic.quickmenu.macros.lua.Vec3Info
import xyz.inorganic.quickmenu.other.KeybindHandler
import kotlin.math.sqrt

object ClientLuaApi : LuaApi {

    private var lastChatMillis = 0L

    override fun cmd(command: String) {
        val player = Minecraft.getInstance().player ?: return
        val trimmed = if (command.startsWith("/")) command.substring(1) else command
        if (trimmed.isNotEmpty()) player.connection.sendCommand(trimmed)
    }

    override fun chat(message: String) {
        val player = Minecraft.getInstance().player ?: return
        lastChatMillis = System.currentTimeMillis()
        val truncated = if (message.length > 256) message.substring(0, 256) else message
        player.connection.sendChat(truncated)
    }

    override fun chatCooldownRemainingTicks(): Long {
        val seconds = QuickMenu.CONFIG.chatCooldownSeconds
        if (seconds <= 0 || lastChatMillis == 0L) return 0
        val interval = seconds * 1000L
        val remaining = interval - (System.currentTimeMillis() - lastChatMillis)
        return if (remaining <= 0) 0 else (remaining + 49) / 50
    }

    override fun key(translationKey: String) = KeybindHandler.pressKey(translationKey)

    override fun print(text: String) = MacroExecutor.printMessage(text)

    override fun notify(text: String) = MacroExecutor.notifyMessage(text)

    override fun run(name: String, args: List<String>): Boolean = MacroExecutor.runNamed(name, args)

    override fun stop(name: String?) {
        if (name == null) {
            MacroExecutor.emergencyStop()
        } else {
            MacroExecutor.stopNamed(name)
        }
    }

    override fun isRunning(name: String): Boolean {
        val button = MacroRegistry.resolveButton(name) ?: return false
        return MacroExecutor.isRunning(button)
    }

    override fun health(): Double = player()?.health?.toDouble() ?: 0.0

    override fun maxHealth(): Double = (player() as? LivingEntity)?.maxHealth?.toDouble() ?: 0.0

    override fun food(): Int = player()?.foodData?.foodLevel ?: 0

    override fun xpLevel(): Int = player()?.experienceLevel ?: 0

    override fun x(): Double = player()?.x ?: 0.0

    override fun y(): Double = player()?.y ?: 0.0

    override fun z(): Double = player()?.z ?: 0.0

    override fun dimension(): String =
        player()?.level()?.dimension()?.identifier()?.toString() ?: ""

    override fun heldItem(): String {
        val stack = player()?.mainHandItem ?: return ""
        if (stack.isEmpty) return ""
        return BuiltInRegistries.ITEM.getKey(stack.item).toString()
    }

    override fun itemCount(itemId: String): Int {
        val player = player() ?: return 0
        val inventory = player.inventory
        var count = inventory.nonEquipmentItems.sumOf { if (itemMatches(it, itemId)) it.count else 0 }
        val offhand = player.offhandItem
        if (itemMatches(offhand, itemId)) count += offhand.count
        return count
    }

    override fun keyDown(translationKey: String): Boolean =
        KeybindHandler.getFromTranslationKey(translationKey)?.isDown == true

    override fun useItem(): Boolean {
        val player = player() ?: return false
        val gameMode: MultiPlayerGameMode = Minecraft.getInstance().gameMode ?: return false
        val result = gameMode.useItem(player, InteractionHand.MAIN_HAND)
        if (result is InteractionResult.Success) {
            MacroUseHold.beginUse()
        }
        return result is InteractionResult.Success
    }

    override fun attack(): Boolean {
        val client = Minecraft.getInstance()
        val player = player() ?: return false
        val entity = client.crosshairPickEntity ?: return false
        client.gameMode?.attack(player, entity) ?: return false
        return true
    }

    override fun selectSlot(slot: Int): Boolean {
        val player = player() ?: return false
        player.inventory.setSelectedSlot(slot.coerceIn(0, 8))
        return true
    }

    override fun equip(itemId: String): Int {
        val player = player() ?: return -1
        val normalized = normalizeRegistryId(itemId)
        val items = player.inventory.nonEquipmentItems
        var found = -1
        for (i in items.indices) {
            if (itemMatches(items[i], normalized)) {
                found = i
                break
            }
        }
        if (found < 0) return -1
        if (found < 9) {
            player.inventory.setSelectedSlot(found)
            return found
        }
        val emptyHotbar = (0..8).firstOrNull { items[it].isEmpty }
        if (emptyHotbar != null && moveItem(found, emptyHotbar)) {
            player.inventory.setSelectedSlot(emptyHotbar)
            return emptyHotbar
        }
        return found
    }

    override fun drop(): Boolean {
        KeybindHandler.pressKey("key.drop")
        return true
    }

    override fun jump(): Boolean {
        val player = player() ?: return false
        player.jumpFromGround()
        return true
    }

    override fun setSneak(on: Boolean) {
        val key = "key.sneak"
        if (on) {
            KeybindHandler.holdKey(key)
            MacroExecutor.noteHeldKey(key)
        } else {
            KeybindHandler.releaseKey(key)
            MacroExecutor.forgetHeldKey(key)
        }
    }

    override fun setSprint(on: Boolean) {
        player()?.setSprinting(on)
    }

    override fun setFly(on: Boolean): Boolean {
        val player = player() ?: return false
        val abilities = player.abilities
        abilities.mayfly = true
        abilities.flying = on
        player.onUpdateAbilities()
        return true
    }

    override fun lookAt(x: Double, y: Double, z: Double) {
        val player = player() ?: return
        val dx = x - player.x
        val dz = z - player.z
        val dy = y - (player.y + player.eyeHeight.toDouble())
        val horizontal = sqrt(dx * dx + dz * dz)
        var yaw = Math.toDegrees(Math.atan2(-dx, dz)).toFloat()
        yaw = ((yaw % 360f) + 540f) % 360f - 180f
        val pitch = Math.toDegrees(Math.atan2(-dy, horizontal)).toFloat().coerceIn(-90f, 90f)
        player.setYRot(yaw)
        player.setXRot(pitch)
    }

    override fun yaw(): Float = player()?.yRot ?: 0f

    override fun pitch(): Float = player()?.xRot ?: 0f

    override fun entities(radius: Double, typeFilter: String?): List<EntityInfo> {
        val player = player() ?: return emptyList()
        val level = player.level() ?: return emptyList()
        val r = radius.coerceIn(1.0, 128.0)
        val filter = typeFilter?.let { normalizeRegistryId(it) }
        val aabb = AABB(
            player.x - r, player.y - r, player.z - r,
            player.x + r, player.y + r, player.z + r
        )
        return runCatching {
            level.getEntities(player, aabb) { e -> e !== player && !e.isRemoved }
                .filter { filter == null || entityRegistryId(it) == filter }
                .map { toEntityInfo(player, it) }
                .sortedBy { it.distance }
                .take(MAX_ENTITY_RESULTS)
        }.getOrDefault(emptyList())
    }

    override fun nearestEntity(typeFilter: String?, radius: Double): EntityInfo? =
        entities(radius, typeFilter).firstOrNull()

    override fun targetEntity(): EntityInfo? {
        val player = player() ?: return null
        val entity = Minecraft.getInstance().crosshairPickEntity ?: return null
        return toEntityInfo(player, entity)
    }

    override fun findEntityByName(name: String, radius: Double): EntityInfo? {
        val needle = name.lowercase()
        return entities(radius, null).firstOrNull {
            it.id.lowercase().contains(needle) || it.name.lowercase().contains(needle)
        }
    }

    override fun players(radius: Double): List<EntityInfo> = entities(radius, "minecraft:player")

    override fun targetBlock(): BlockInfo? {
        val player = player() ?: return null
        val level = player.level() ?: return null
        val hit = Minecraft.getInstance().hitResult as? BlockHitResult ?: return null
        return blockInfoAt(player, level, hit.blockPos)
    }

    override fun blockBelow(): BlockInfo? {
        val player = player() ?: return null
        val level = player.level() ?: return null
        return blockInfoAt(player, level, player.blockPosition().below())
    }

    override fun findBlocks(blockId: String, radius: Int): List<BlockInfo> {
        val player = player() ?: return emptyList()
        val level = player.level() ?: return emptyList()
        val r = radius.coerceIn(1, MAX_BLOCK_RADIUS)
        val target = normalizeRegistryId(blockId)
        val center = player.blockPosition()
        val minY = center.y - BLOCK_SCAN_Y_RANGE
        val maxY = center.y + BLOCK_SCAN_Y_RANGE
        val results = mutableListOf<BlockInfo>()

        val minChunkX = (center.x - r) shr 4
        val maxChunkX = (center.x + r) shr 4
        val minChunkZ = (center.z - r) shr 4
        val maxChunkZ = (center.z + r) shr 4

        chunkLoop@ for (cx in minChunkX..maxChunkX) {
            for (cz in minChunkZ..maxChunkZ) {
                val chunk = runCatching { level.getChunk(cx, cz) }.getOrNull() ?: continue
                val startX = maxOf(center.x - r, cx shl 4)
                val endX = minOf(center.x + r, (cx shl 4) + 15)
                val startZ = maxOf(center.z - r, cz shl 4)
                val endZ = minOf(center.z + r, (cz shl 4) + 15)
                for (x in startX..endX) {
                    for (z in startZ..endZ) {
                        for (y in minY..maxY) {
                            val pos = BlockPos(x, y, z)
                            val state = runCatching { chunk.getBlockState(pos) }.getOrNull() ?: continue
                            val id = runCatching {
                                BuiltInRegistries.BLOCK.getKey(state.block).toString()
                            }.getOrNull() ?: continue
                            if (id == target) {
                                results.add(BlockInfo(id, x, y, z, blockDistance(player, pos)))
                                if (results.size >= MAX_BLOCK_RESULTS) break@chunkLoop
                            }
                        }
                    }
                }
            }
        }
        return results
    }

    override fun inventoryEntries(): List<InventoryEntry> {
        val player = player() ?: return emptyList()
        val items = player.inventory.nonEquipmentItems
        val result = mutableListOf<InventoryEntry>()
        for (i in items.indices) {
            val stack: ItemStack = items[i]
            if (stack.isEmpty) continue
            val id = BuiltInRegistries.ITEM.getKey(stack.item).toString()
            result.add(InventoryEntry(id, stack.count, i))
        }
        return result
    }

    override fun dayTime(): Long {
        val level = player()?.level() ?: return 0
        return level.defaultClockTime
    }

    override fun isRaining(): Boolean = player()?.level()?.isRaining ?: false

    override fun isThundering(): Boolean = player()?.level()?.isThundering ?: false

    override fun biome(): String {
        val player = player() ?: return ""
        val level = player.level() ?: return ""
        val pos = player.blockPosition()
        return runCatching {
            level.getBiome(pos)
                .unwrapKey()
                .map { it.identifier().toString() }
                .orElse("")
        }.getOrDefault("")
    }

    override fun lightLevel(): Int {
        val player = player() ?: return 0
        val level = player.level() ?: return 0
        return runCatching { level.getMaxLocalRawBrightness(player.blockPosition()) }.getOrDefault(0)
    }

    override fun velocity(): Vec3Info? {
        val movement = player()?.deltaMovement ?: return null
        return Vec3Info(movement.x, movement.y, movement.z)
    }

    override fun speed(): Double = player()?.deltaMovement?.length() ?: 0.0

    override fun onGround(): Boolean = player()?.onGround() ?: false

    override fun timeSinceHurtMillis(): Long = PlayerTracker.timeSinceHurtMillis()

    override fun air(): Int = player()?.airSupply ?: 0

    override fun maxAir(): Int = player()?.maxAirSupply ?: 0

    override fun absorption(): Double = player()?.absorptionAmount?.toDouble() ?: 0.0

    override fun saturation(): Double = player()?.foodData?.saturationLevel?.toDouble() ?: 0.0

    override fun isOnFire(): Boolean = player()?.isOnFire() ?: false

    override fun isUnderwater(): Boolean = player()?.isUnderWater() ?: false

    override fun isInWater(): Boolean = player()?.isInWater() ?: false

    override fun isSwimming(): Boolean = player()?.isSwimming() ?: false

    override fun isFallFlying(): Boolean = player()?.isFallFlying() ?: false

    override fun isSneaking(): Boolean = player()?.isCrouching() ?: false

    override fun isSprinting(): Boolean = player()?.isSprinting() ?: false

    override fun isOnLadder(): Boolean = player()?.onClimbable() ?: false

    override fun isRiding(): Boolean = player()?.vehicle != null

    override fun gameMode(): String = player()?.gameMode()?.name?.lowercase() ?: ""

    override fun facing(): String {
        val yRot = player()?.yRot ?: return ""
        return facingFromYaw(yRot)
    }

    internal fun facingFromYaw(yaw: Float): String {
        val deg = ((yaw % 360f) + 360f) % 360f
        return when {
            deg < 22.5f || deg >= 337.5f -> "south"
            deg < 67.5f -> "south_west"
            deg < 112.5f -> "west"
            deg < 157.5f -> "north_west"
            deg < 202.5f -> "north"
            deg < 247.5f -> "north_east"
            deg < 292.5f -> "east"
            else -> "south_east"
        }
    }

    override fun distanceTo(x: Double, y: Double, z: Double): Double {
        val p = player() ?: return 0.0
        val dx = x - p.x
        val dy = y - p.y
        val dz = z - p.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    override fun setRotation(yaw: Float, pitch: Float) {
        val p = player() ?: return
        p.setYRot(yaw)
        p.setXRot(pitch.coerceIn(-90f, 90f))
    }

    override fun sound(soundId: String, pitch: Double, volume: Double): Boolean {
        val player = player() ?: return false
        val event = resolveSound(soundId) ?: return false
        player.playSound(event, volume.toFloat(), pitch.toFloat())
        return true
    }

    override fun actionbar(text: String) {
        player()?.sendOverlayMessage(Component.literal(text))
    }

    override fun itemDamage(slot: Int?): ItemDamageInfo? {
        val stack = stackAt(slot) ?: return null
        if (!stack.isDamageableItem()) return null
        val damage = stack.damageValue
        val max = stack.maxDamage
        return ItemDamageInfo(damage, max, (max - damage).coerceAtLeast(0))
    }

    override fun itemName(slot: Int?): String? = stackAt(slot)?.displayName?.string

    override fun itemEnchants(slot: Int?): List<EnchantInfo>? {
        val stack = stackAt(slot) ?: return null
        val enchants = stack.enchantments
        return enchants.keySet().map { holder ->
            EnchantInfo(
                id = holder.unwrapKey().map { it.identifier().toString() }.orElse(""),
                level = enchants.getLevel(holder)
            )
        }
    }

    override fun lookAtEntity(name: String?, radius: Double): Boolean {
        val player = player() ?: return false
        val entity = findNearestEntity(name, radius) ?: return false
        val eye = entity.eyePosition
        lookAt(eye.x, eye.y, eye.z)
        return true
    }

    override fun attackEntity(name: String?, radius: Double): Boolean {
        val player = player() ?: return false
        val entity = findNearestEntity(name, radius) ?: return false
        val gameMode = Minecraft.getInstance().gameMode ?: return false
        gameMode.attack(player, entity)
        return true
    }

    override fun raycast(maxDistance: Double): RaycastInfo? {
        val player = player() ?: return null
        val d = maxDistance.coerceIn(1.0, 128.0)
        val hit = runCatching { player.raycastHitResult(d.toFloat(), player) }.getOrNull()
        if (hit is BlockHitResult && hit.type == HitResult.Type.BLOCK) {
            val level = player.level() ?: return null
            return RaycastInfo(
                type = "block",
                entity = null,
                block = blockInfoAt(player, level, hit.blockPos),
                face = directionName(hit.direction)
            )
        }
        if (hit is EntityHitResult && hit.type == HitResult.Type.ENTITY) {
            val entity = hit.entity
            if (entity !== player && !entity.isRemoved) {
                return RaycastInfo("entity", toEntityInfo(player, entity), null, "")
            }
        }
        val picked = Minecraft.getInstance().crosshairPickEntity
        if (picked != null && picked !== player && !picked.isRemoved && player.distanceTo(picked) <= d) {
            return RaycastInfo("entity", toEntityInfo(player, picked), null, "")
        }
        return null
    }

    private fun findNearestEntity(name: String?, radius: Double): net.minecraft.world.entity.Entity? {
        val player = player() ?: return null
        val level = player.level() ?: return null
        val r = radius.coerceIn(1.0, 128.0)
        val needle = name?.lowercase()
        val aabb = AABB(
            player.x - r, player.y - r, player.z - r,
            player.x + r, player.y + r, player.z + r
        )
        return runCatching {
            level.getEntities(player, aabb) { e -> e !== player && !e.isRemoved }
                .filter { e ->
                    needle == null ||
                        entityRegistryId(e).lowercase().contains(needle) ||
                        e.displayName.string.lowercase().contains(needle)
                }
                .minByOrNull { player.distanceTo(it) }
        }.getOrNull()
    }

    private fun directionName(direction: Direction): String = direction.name.lowercase()

    override fun useBlock(): Boolean {
        val player = player() ?: return false
        val hit = Minecraft.getInstance().hitResult as? BlockHitResult ?: return false
        val gameMode = Minecraft.getInstance().gameMode ?: return false
        val result = gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit)
        return result is InteractionResult.Success
    }

    override fun setAttackHeld(held: Boolean) {
        val key = "key.attack"
        if (held) {
            KeybindHandler.holdKey(key)
            MacroExecutor.noteHeldKey(key)
        } else {
            KeybindHandler.releaseKey(key)
            MacroExecutor.forgetHeldKey(key)
        }
    }

    override fun closeScreen() {
        Minecraft.getInstance().gui.setScreen(null)
    }

    override fun chatCount(): Int = ChatCapture.count()

    override fun chatAt(index: Int): ChatEntry? = ChatCapture.at(index)

    override fun pingMs(): Int {
        val ping = ChatCapture.lastPingMillis
        return if (ping < 0) -1 else ping.toInt()
    }

    override fun tickCount(): Long = PlayerTracker.tickCount

    override fun storageGet(key: String): String? = MacroStorage.get(key)

    override fun storageSet(key: String, value: String) = MacroStorage.set(key, value)

    override fun storageDelete(key: String) = MacroStorage.delete(key)

    override fun storageAll(): Map<String, String> = MacroStorage.all()

    override fun moveItem(fromSlot: Int, toSlot: Int): Boolean {
        val (gameMode, player) = inventoryContext() ?: return false
        if (fromSlot !in 0..35 || toSlot !in 0..35) return false
        val menu = player.containerMenu
        val menuFrom = menuSlotFor(fromSlot)
        val menuTo = menuSlotFor(toSlot)
        if (menuFrom >= menu.slots.size || menuTo >= menu.slots.size) return false
        if (!menu.carried.isEmpty) return false
        if (!menu.slots.get(menuFrom).hasItem()) return false
        gameMode.handleContainerInput(InventoryMenu.CONTAINER_ID, menuFrom, 0, ContainerInput.PICKUP, player)
        if (menu.carried.isEmpty) return false
        gameMode.handleContainerInput(InventoryMenu.CONTAINER_ID, menuTo, 0, ContainerInput.PICKUP, player)
        return true
    }

    override fun pickupSlot(slot: Int): Boolean {
        val (gameMode, player) = inventoryContext() ?: return false
        if (slot !in 0..35) return false
        val menu = player.containerMenu
        val menuSlot = menuSlotFor(slot)
        if (menuSlot >= menu.slots.size) return false
        if (!menu.slots.get(menuSlot).hasItem() && menu.carried.isEmpty) return false
        gameMode.handleContainerInput(InventoryMenu.CONTAINER_ID, menuSlot, 0, ContainerInput.PICKUP, player)
        return true
    }

    override fun cursorItem(): InventoryEntry? {
        val player = player() ?: return null
        val carried = player.containerMenu.carried
        if (carried.isEmpty) return null
        return InventoryEntry(
            id = BuiltInRegistries.ITEM.getKey(carried.item).toString(),
            count = carried.count,
            slot = -1
        )
    }

    override fun setCursor(itemId: String, count: Int): Boolean {
        val player = player() ?: return false
        val item = resolveItem(itemId) ?: return false
        player.containerMenu.setCarried(ItemStack(item, count.coerceIn(1, 99)))
        return true
    }

    override fun passive(condition: LuaValue?) {
        MacroExecutor.notePassiveCondition(condition)
    }

    private fun inventoryContext(): Pair<MultiPlayerGameMode, net.minecraft.client.player.LocalPlayer>? {
        val player = player() ?: return null
        if (player.hasContainerOpen()) return null
        val gameMode = Minecraft.getInstance().gameMode ?: return null
        return gameMode to player
    }

    private fun menuSlotFor(inventorySlot: Int): Int =
        if (inventorySlot < 9) InventoryMenu.USE_ROW_SLOT_START + inventorySlot else inventorySlot

    private fun stackAt(slot: Int?): ItemStack? {
        val player = player() ?: return null
        val stack =
            if (slot == null) player.inventory.selectedItem
            else player.inventory.getItem(slot.coerceIn(0, 35))
        return if (stack.isEmpty) null else stack
    }

    private fun resolveSound(soundId: String): SoundEvent? {
        val registry = BuiltInRegistries.SOUND_EVENT
        val normalized = normalizeRegistryId(soundId)
        for (event in registry) {
            if (registry.getKey(event).toString() == normalized) return event
        }
        return null
    }

    private fun resolveItem(itemId: String): Item? {
        val normalized = normalizeRegistryId(itemId)
        val path = normalized.substringAfter(":")
        for (item in BuiltInRegistries.ITEM) {
            val key = BuiltInRegistries.ITEM.getKey(item)
            if (key.toString() == normalized) return item
            if (key.namespace == "minecraft" && key.path == path) return item
        }
        return null
    }

    private fun player() = Minecraft.getInstance().player

    private fun entityRegistryId(entity: net.minecraft.world.entity.Entity): String =
        BuiltInRegistries.ENTITY_TYPE.getKey(entity.type).toString()

    private fun toEntityInfo(player: net.minecraft.world.entity.player.Player, entity: net.minecraft.world.entity.Entity): EntityInfo {
        val customName = entity.customName
        return EntityInfo(
            id = entityRegistryId(entity),
            name = if (customName != null) customName.string else entity.displayName.string,
            health = (entity as? LivingEntity)?.health?.toDouble() ?: -1.0,
            x = entity.x,
            y = entity.y,
            z = entity.z,
            distance = player.distanceTo(entity).toDouble(),
            isHostile = entity is Monster
        )
    }

    private fun blockInfoAt(
        player: net.minecraft.world.entity.player.Player,
        level: net.minecraft.world.level.Level,
        pos: BlockPos
    ): BlockInfo {
        val id = runCatching {
            BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).block).toString()
        }.getOrDefault("")
        return BlockInfo(id, pos.x, pos.y, pos.z, blockDistance(player, pos))
    }

    private fun blockDistance(
        player: net.minecraft.world.entity.player.Player,
        pos: BlockPos
    ): Double {
        val dx = pos.x + 0.5 - player.x
        val dy = pos.y + 0.5 - player.y
        val dz = pos.z + 0.5 - player.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    private fun normalizeRegistryId(id: String): String =
        if (id.contains(':')) id else "minecraft:$id"

    private fun itemMatches(stack: ItemStack, registryId: String): Boolean {
        if (stack.isEmpty) return false
        val key = BuiltInRegistries.ITEM.getKey(stack.item)
        return "$key" == registryId || key.path == registryId.substringAfter(":")
    }

    private const val MAX_ENTITY_RESULTS = 256
    private const val MAX_BLOCK_RADIUS = 32
    private const val MAX_BLOCK_RESULTS = 512
    private const val BLOCK_SCAN_Y_RANGE = 24
}

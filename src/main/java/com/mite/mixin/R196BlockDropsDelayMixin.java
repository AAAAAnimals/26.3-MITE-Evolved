package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 **方块掉落的拾取延迟**：默认 10，**玩家采掘 ⇒ 0（立刻可捡）**（canonical {@code aqz.dropBlockAsItem_do:1360-1378}，
 * O-243 第 1 条）。
 *
 * <pre>
 * aqz:1367-1375  ss entity_item = info.createEntityItem(item_stack);
 *                entity_item.b = 10;                                  // 默认
 *                if (info.wasPickedByPlayer()) {
 *                   uf player = info.getResponsiblePlayer();
 *                   entity_item.x = entity_item.y = entity_item.z = 0.0;
 *                   atc player_center = player.getCenterPoint();
 *                   entity_item.b(player_center.c, player_center.d, player_center.e);
 *                   entity_item.b = 0;                                // 玩家采掘 ⇒ 立即可捡
 *                } else if (info.wasWindfall()) { … }
 * </pre>
 *
 * <p><b>映射</b>：现代 {@code Block.dropResources(state, level, pos, blockEntity, breaker, tool):394-406} 是**玩家采掘**
 * 唯一入口（{@code playerDestroy:471} 调它），内部 {@code popResource(Level,Supplier,ItemStack):433-439} 对每个掉落调
 * {@code entity.setDefaultPickUpDelay()}（= 10，已与 R196 默认一致）。本 mixin 只在 breaker 是 {@link Player} 时把那次
 * 调用**重定向**为 {@code setNoPickUpDelay()}（= 0）。
 *
 * <p><b>时序</b>：{@code dropResources} 的 getDrops/popResource 全部同步执行 ⇒ 用线程本地标志包住调用即可，无跨 tick 状态。
 *
 * <p><b>登记</b>：{@code windfall} 分支（{@code aqz:1376-1378} 仅把移动量归零）未接（不在 O-243 的三条语义内）。
 * <p>2026-10-22（FS-DROP-01）：{@code aqz:1372-1374} 的「移到玩家中心」已接——在 {@code setDefaultPickUpDelay}
 * 重定向里对被玩家采掘的掉落实体 {@code setDeltaMovement(0,0,0) + setPos(玩家中心)}（中心 = {@code y + bbHeight×0.5}，
 * 对应 {@code nn.getCenterPoint:2977-2978}），再 {@code setNoPickUpDelay()}。
 */
@Mixin(Block.class)
public abstract class R196BlockDropsDelayMixin {
	@Unique
	private static final ThreadLocal<Player> MITE_PLAYER_MINED = new ThreadLocal<>();

	@Unique
	private static int mite$dropDepth;

	/** aqz:1370 {@code info.wasPickedByPlayer()}。 */
	@Inject(
			method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("HEAD"))
	private static void mite$r196MarkPlayerMinedArgs(net.minecraft.world.level.block.state.BlockState state,
			net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
			net.minecraft.world.level.block.entity.BlockEntity blockEntity, Entity breaker,
			net.minecraft.world.item.ItemStack tool, CallbackInfo ci) {
		mite$dropDepth++;

		if (mite$dropDepth == 1) {
			MITE_PLAYER_MINED.set(breaker instanceof Player player ? player : null);
		}
	}

	@Inject(
			method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("RETURN"))
	private static void mite$r196ClearPlayerMined(CallbackInfo ci) {
		mite$dropDepth--;

		if (mite$dropDepth <= 0) {
			mite$dropDepth = 0;
			MITE_PLAYER_MINED.remove();
		}
	}

	/**
	 * {@code popResource:436 entity.setDefaultPickUpDelay()}。
	 *
	 * <p>aqz:1360-1369 只有 {@code wasPickedByPlayer()} 才 {@code b = 0}（拾取延迟 0）——
	 * canonical 全树仅 {@code BlockBush.java:117} 右键采摘会置该标志（经
	 * {@link com.mite.content.MitePickedByPlayer} 传递）。普通挖掘保持 10 tick 延迟并留在方块原位。
	 */
	@Redirect(
			method = "popResource(Lnet/minecraft/world/level/Level;Ljava/util/function/Supplier;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/item/ItemEntity;setDefaultPickUpDelay()V"))
	private static void mite$r196DefaultOrZeroDelay(ItemEntity entity) {
		Player player = com.mite.content.MitePickedByPlayer.player();

		if (player != null) {
			// aqz:1372-1375：移动量归零（实体 u/v/w = 0），位置 = getCenterPoint()（x, y + 身高×0.5, z），拾取延迟 0。
			entity.setDeltaMovement(0.0, 0.0, 0.0);
			entity.setPos(player.getX(), player.getY() + player.getBbHeight() * 0.5F, player.getZ());
			entity.setNoPickUpDelay();
		} else {
			entity.setDefaultPickUpDelay();   // aqz:1369 `entity_item.b = 10;`（现代默认同为 10）
		}
	}

	/**
	 * R196 {@code aqz.dropBlockAsItem_do:1380-1384}：爆炸掉落先入 {@code pending_entity_spawns}
	 * （`world.I() + 1`），下一 tick 由 {@code abw.checkPendingEntitySpawns:3298-3310} 按插入序入世。
	 * 现代爆炸在 {@code ServerExplosion.interactWithBlocks:214-225} 末尾统一 {@code popResource}，
	 * 该窗口内把 {@code Level.addFreshEntity} 换成 {@link MiteSpawnPendingList#enqueue}。
	 */
	@Redirect(
			method = "popResource(Lnet/minecraft/world/level/Level;Ljava/util/function/Supplier;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
	private static boolean mite$r196QueueExplosionDrop(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.Entity entity) {
		if (com.mite.content.MiteExplosionDropContext.inPendingSpawnWindow()
				&& level instanceof net.minecraft.server.level.ServerLevel serverLevel
				&& entity instanceof ItemEntity itemEntity) {
			com.mite.content.MiteSpawnPendingList.enqueue(serverLevel, itemEntity,
					serverLevel.getOverworldClockTime() + 1L);
			com.mite.content.MiteExplosionDropContext.applyMotion(itemEntity);
			return true;
		}

		return level.addFreshEntity(entity);
	}
}

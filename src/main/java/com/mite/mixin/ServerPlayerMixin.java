package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import com.mite.content.MiteAncientMetalBucket;
import com.mite.content.MiteEntityFX;
import com.mite.content.MiteMetalBuckets;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.level.portal.TeleportTransition;

import com.mite.content.MitePortalGrace;
import com.mite.content.MiteSpawnPendingList;

/**
 * MITE 睡觉限制。
 *
 * <p><b>FS-SLEEP-09（2026-10-22）</b>：R196 {@code jv:1034-1050} 上床**没有时间门**——白天也可以躺下，
 * 只是不会入睡（时间窗在 {@code js:187}，现由 {@code MiteSleepFastForward.inSleepWindow} 承担；血月由
 * {@code js:184} 走温和唤醒）。因此原先 R103「21:00 前禁止 startSleeping」与 R101「血月禁止 startSleeping」
 * 两条硬拒**已移除**，只保留 R196 的诅咒门（{@code bdi:64}）。
 */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin implements MitePortalGrace {

	@org.spongepowered.asm.mixin.Unique
	private int mite$portalGraceTicks;

	@Override
	public boolean mite$isPortalGraceActive() {
		return this.mite$portalGraceTicks > 0;
	}

	/** bdi:50-54 -> ka:1068-1069: loaded destination shortens the 600-tick transfer guard. */
	@Override
	public void mite$confirmPortalArrival() {
		this.mite$portalGraceTicks = Math.min(this.mite$portalGraceTicks, 60);
	}

	@org.spongepowered.asm.mixin.Unique
	private boolean mite$personalAchievementsSynced;

	/** jv:616/1474: initial player synchronization includes persisted personal stats. */
	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$decrementPortalGrace(CallbackInfo ci) {
		if (this.mite$portalGraceTicks > 0) {
			this.mite$portalGraceTicks--;
		}
		if (!this.mite$personalAchievementsSynced) {
			com.mite.content.MiteAchievementGrant.syncPlayerStats((ServerPlayer) (Object) this);
			this.mite$personalAchievementsSynced = true;
		}
	}

	/** uf:338-340 updates only the current menu, before use-item completion and validity closure. */
    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;broadcastChanges()V",
            shift = At.Shift.BEFORE))
    private void mite$tickCurrentCraftingMenu(CallbackInfo ci) {
        var menu = ((ServerPlayer) (Object) this).containerMenu;
        if (menu instanceof net.minecraft.world.inventory.AbstractCraftingMenu
                && menu instanceof com.mite.content.MiteCraftingTier crafting) {
            crafting.mite$tickCraftingLogic();
        }
    }

	/** jv:468-488,648: quench the main inventory after the player tick, not on body contact. */
	@Inject(method = "doTick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;tick()V", shift = At.Shift.AFTER))
	private void mite$quenchCarriedLavaBuckets(CallbackInfo ci) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		var pos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
		var water = player.level().getBlockState(pos);
		if (!water.is(Blocks.WATER)) return;
		int meta = water.getValue(net.minecraft.world.level.block.LiquidBlock.LEVEL);
		float depth = ((meta >= 8 ? 0 : meta) + 1) / 9.0F - 0.11111111F;
		if (player.getEyeY() >= pos.getY() + 1 - depth) return; // nn:1410-1422 / apc:51-56

		Inventory inventory = player.getInventory();
		boolean quenched = false;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.isEmpty() || MiteAncientMetalBucket.contentOf(stack.getItem()) != MiteAncientMetalBucket.Content.LAVA) continue;
			var stone = MiteMetalBuckets.itemFor(MiteAncientMetalBucket.metalOf(stack.getItem()), MiteAncientMetalBucket.Content.STONE);
			inventory.setItem(i, new ItemStack(stone, stack.getCount()));
			quenched = true;
		}
		if (quenched) MiteEntityFX.steamWithHiss((ServerLevel) player.level(), player);
	}

	/** uf.l_: pending explosion drops are checked from each player tick, not world-tick tail. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196FlushPendingSpawns(CallbackInfo ci) {
		MiteSpawnPendingList.flush((ServerLevel) ((ServerPlayer) (Object) this).level());
	}

	@org.spongepowered.asm.mixin.Unique
	private ServerLevel mite$portalTransferFrom;

	@Inject(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;", at = @At("HEAD"))
	private void mite$capturePortalTransferSource(TeleportTransition transition,
			CallbackInfoReturnable<ServerPlayer> cir) {
		this.mite$portalTransferFrom = ((ServerPlayer) (Object) this).level();
	}

	@Inject(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;", at = @At("RETURN"))
	private void mite$setPortalGraceAfterTransfer(TeleportTransition transition,
			CallbackInfoReturnable<ServerPlayer> cir) {
		ServerPlayer result = cir.getReturnValue();
		if (result != null && this.mite$portalTransferFrom != null
				&& this.mite$portalTransferFrom != transition.newLevel()) {
			this.mite$portalGraceTicks = 600;
		}
		this.mite$portalTransferFrom = null;
	}

	/** uf.k:1698-1708: movement statistics entry, not a stationary player tick. */
	@Inject(method = "checkRidingStatistics", at = @At("HEAD"))
	private void mite$railMovement(double dx, double dy, double dz, CallbackInfo ci) {
		com.mite.content.MiteAchievementGrant.checkOnARail((ServerPlayer) (Object) this, dx, dy, dz);
	}

	/** R196 hn:320-327: bed candidates are searched before modern respawn dispatch. */
	@Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
	private void mite$r196BedRespawn(boolean consume, TeleportTransition.PostTeleportTransition post,
			CallbackInfoReturnable<TeleportTransition> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		com.mite.content.MiteRespawnRuntime.tryBed(self, consume, post).ifPresent(cir::setReturnValue);
	}

	/** hn:298-306新建重生玩家后复制三营养素/胰岛素；uf:2014-2026另管FoodStats。 */
	@Inject(method = "restoreFrom", at = @At("TAIL"))
	private void mite$restoreNutrients(ServerPlayer oldPlayer, boolean restoreAll, CallbackInfo ci) {
		if (restoreAll && ((ServerPlayer)(Object)this).getFoodData() instanceof com.mite.food.MiteFoodData toFood) {
			// canonical hn.java:298-306：死亡重生走「新建 jv（新 ux：satiation/nutrition=营养上限）→
			// 只复制三营养素+胰岛素」，不是把整个 ux 搬过来（审计 01-P1「死亡重生营养复制」）。
			toFood.mite$stats().resetForRespawn();
		}
		if (this instanceof com.mite.player.MitePlayerData to
				&& oldPlayer instanceof com.mite.player.MitePlayerData from) {
			to.mite$setProtein(from.mite$getProtein());
			to.mite$setEssentialFats(from.mite$getEssentialFats());
			to.mite$setPhytonutrients(from.mite$getPhytonutrients());
			to.mite$setInsulinResistance(from.mite$getInsulinResistance());
			// canonical hn:306 + jv:168-169：等级状态机单独复制，不能靠 setInsulinResistance 重算（会丢 mild/moderate 保级语义）。
			to.mite$setInsulinResistanceLevel(from.mite$getInsulinResistanceLevel());
			to.mite$setSkills(from.mite$getSkills());
		}
		// jv:315 plus jv:313: the daily skill-learning marker survives player reconstruction.
		((ServerPlayer) (Object) this).setAttached(com.mite.content.MiteAttachments.LAST_SKILL_LEARNED_ON_DAY,
				oldPlayer.getAttachedOrElse(com.mite.content.MiteAttachments.LAST_SKILL_LEARNED_ON_DAY, 0));
		// hn:315 copies stats even when inventory/health are reset by death.
		ServerPlayer self = (ServerPlayer) (Object) this;
		self.setAttached(com.mite.content.MiteAttachments.PLAYER_ACHIEVEMENTS,
				java.util.List.copyOf(oldPlayer.getAttachedOrElse(
						com.mite.content.MiteAttachments.PLAYER_ACHIEVEMENTS, java.util.List.of())));
		this.mite$personalAchievementsSynced = false;
		// UUID不变但实体已替换，清除旧快照使首次FoodData tick强制重同步。
		com.mite.content.MiteStatsSync.clear(oldPlayer.getUUID());
		// R196 hn:391 / jv.syncClientPlayer:1473：重生后重发村庄解锁位（权威值）。
		com.mite.content.MiteWorldInfoData.of(((ServerPlayer) (Object) this).level())
				.syncTo((ServerPlayer) (Object) this);
	}

	/**
	 * F-0918：canonical {@code uf:470-476} 在每次累加移动统计之后无条件执行
	 * {@code this.a(la.k, 1); if (this.o == null) { this.e = null; }} —— 只要没有载具就清掉矿车原点，
	 * 原地下车（位移为 0）同样清。
	 *
	 * <p>26.3 的对应调用点是 {@code ServerPlayer.checkMovementStatistics(double,double,double)}
	 * （{@code reference/mc-26.3-src/net/minecraft/server/level/ServerPlayer.java:1489}，其主干
	 * {@code !isPassenger() && !didNotMove(...)} 正是 uf:470-473 的统计分支），由
	 * {@code ServerGamePacketListenerImpl.java:525}（移动包）与 {@code :1232}（传送后）调用；
	 * {@code rideTick:1481-1487 -> checkRidingStatistics:1539} 是互斥的另一条，挂那里会漏掉下车。
	 * 故在此方法 TAIL 复刻 uf:474-476。
	 */
	@Inject(method = "checkMovementStatistics(DDD)V", at = @At("TAIL"))
	private void mite$clearRailOriginAfterMovement(double dx, double dy, double dz, CallbackInfo ci) {
		com.mite.content.MiteAchievementGrant.clearRailOriginIfUnmounted((ServerPlayer) (Object) this);
	}
}

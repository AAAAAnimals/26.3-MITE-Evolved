package com.mite.mixin;

import com.mite.content.MiteDigger;
import com.mite.food.MiteFoodData;

import com.mojang.datafixers.util.Either;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 睡眠规则（{@code jv.tryToSleepInBedAt:1034-1056} + {@code uf.l_():403-430}）。
 *
 * <pre>
 * jv.tryToSleepInBedAt:  if (!inBed() &amp;&amp; T() &amp;&amp; world.t.d()) {
 *    getHostileEntityNearBed != null → "tile.bed.notSafe"        // 现代 NOT_SAFE ✓
 *    isOutdoors(x,y,z)             → "tile.bed.notSheltered"     // R196 独有：需有遮蔽
 *    isStarving()                  → "tile.bed.tooHungry"        // 营养 == 0
 *    !isAirOrPassableBlock(x,y+1,z) → "tile.bed.obstructed"      // 现代 OBSTRUCTED ✓
 *    hasPotionEffect(ni.u=poison)   → "tile.bed.poisoned"
 *    isHostileEntityDiggingNearBed  → "tile.bed.mobsDigging"
 * } else getIntoBed
 * uf.l_(): 睡眠中若附近僵尸挖掘 → 唤醒 + "tile.bed.wakeMobs"；否则饥饿 → 唤醒 + "tile.bed.wakeHungry"。
 * </pre>
 *
 * <p>{@code abw.isOutdoors:5561-...} = 7×7 天顶检查（任一列可见天空即户外）；{@code uf.isStarving:1886} = 营养 == 0；
 * {@code uf.isHostileEntityDiggingNearBed:1355-...} = 8×5×8 内 {@code tw} 且 {@code is_destroying_block}
 * （端口 {@link MiteDigger}）。躺床本身不限制时刻；渐睡夜间窗由 R196SleepCycleMixin 控制。
 *
 * <p>准入严格按主世界门与上述检查顺序；对应 R196 player.a(key) 的提示进入聊天通道。
 */
@Mixin(ServerPlayer.class)
public abstract class R196SleepMixin {
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "stopSleepInBed",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isSleeping()Z"))
	private boolean mite$physicalBedWake(boolean sleeping) {
		return ((ServerPlayer) (Object) this).getSleepingPos().isPresent();
	}
	@Inject(method = "startSleepInBed", at = @At("HEAD"), cancellable = true)
	private void mite$r196SleepChecks(AbstractBedBlock bedBlock, BlockState bedBlockState, BedRule rule, BlockPos pos,
			CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;

		// jv:1035 `if (!this.inBed() && this.T() && this.q.t.d())`：inBed = 床位存在（isSleeping 已被覆写为
		// conscious==SLEEPING，不能用作在床判定；本 mixin 只在「尚未在床」时做准入检查）。
		if (self.getSleepingPos().isPresent() || !self.isAlive() || !Level.OVERWORLD.equals(self.level().dimension())) {
			cir.setReturnValue(Either.left(Player.BedSleepingProblem.OTHER_PROBLEM));
			return;
		}

		// jv:1036-1047 检查**顺序**：hostile → outdoors → starving → obstructed → poison → digging。
		if (mite$hostileNearBed(self.level(), pos) != null) {
			mite$deny(self, cir, "tile.bed.notSafe");
		} else if (!mite$isSheltered(self.level(), pos)) {
			mite$deny(self, cir, "tile.bed.notSheltered");
		} else if (mite$isStarving(self)) {
			mite$deny(self, cir, "tile.bed.tooHungry");
		} else if (!mite$isAirOrPassable(self.level(), pos.above())) {
			mite$deny(self, cir, "tile.bed.obstructed");
		} else if (self.hasEffect(MobEffects.POISON)) {
			mite$deny(self, cir, "tile.bed.poisoned");
		} else if (mite$diggingNearBed(self.level(), pos)) {
			mite$deny(self, cir, "tile.bed.mobsDigging");
		} else if (self.startSleeping(pos)) {
			// jv:1049-1054 / uf:1417-1438: lie down first, then silently set the bed spawn.
			self.setRespawnPosition(new ServerPlayer.RespawnConfig(
					net.minecraft.world.level.storage.LevelData.RespawnData.of(
						self.level().dimension(), pos, self.getYRot(), self.getXRot()), false), false);
			self.level().updateSleepingPlayerList();
			cir.setReturnValue(Either.right(Unit.INSTANCE));
		} else {
			cir.setReturnValue(Either.left(Player.BedSleepingProblem.OTHER_PROBLEM));
		}
	}

	@Unique
	private static net.minecraft.world.entity.Mob mite$hostileNearBed(Level level, BlockPos pos) {
		var box = new net.minecraft.world.phys.AABB(pos.getX() - 8.0, pos.getY() - 5.0, pos.getZ() - 8.0,
				pos.getX() + 8.0, pos.getY() + 5.0, pos.getZ() + 8.0);
		var mobs = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box);
		net.minecraft.world.entity.Mob nearest = null;
		double nearestDistance = 1000.0;
		for (var mob : mobs) {
			if (!(mob instanceof net.minecraft.world.entity.monster.Enemy)
					&& !(mob instanceof com.mite.content.MiteEarthElemental)
					&& !(mob instanceof com.mite.content.MiteHellhound)
					&& mob.getType() != net.minecraft.world.entity.EntityTypes.ENDER_DRAGON) continue;
			float dx = net.minecraft.util.Mth.floor(mob.getX()) - pos.getX();
			float dy = net.minecraft.util.Mth.floor(mob.getY()) - pos.getY();
			float dz = net.minecraft.util.Mth.floor(mob.getZ()) - pos.getZ();
			double distance = dx * dx + dy * dy + dz * dz; // abw float overload
			if (nearest != null && !(distance < nearestDistance)) continue;
			var path = mob.getNavigation().createPath(pos, 0, 24);
			if (path == null) continue;
			var end = path.getEndNode();
			if (Math.abs(end.x - pos.getX()) <= 1 && Math.abs(end.y - pos.getY()) <= 1 && Math.abs(end.z - pos.getZ()) <= 1) {
				nearest = mob;
				nearestDistance = distance;
			}
		}
		return nearest;
	}

	@Unique
	private static double sq(int value) {
		return (double) value * (double) value;
	}

	/** R196 {@code abw.isAirOrPassableBlock(x,y,z,false)}：空气或可穿过的方块（碰撞形状为空）。 */
	@Unique
	private static boolean mite$isAirOrPassable(Level level, BlockPos pos) {
		if (pos.getY() < 0 || pos.getY() > 255) return true;
		if (!level.hasChunkAt(pos)) return false;
		BlockState state = level.getBlockState(pos);
		return state.isAir() || (!state.liquid() && !state.isSolid());
	}

	@Unique private BlockPos mite$wakeBed;
	@Unique private net.minecraft.world.entity.Entity mite$wakeCause;

	@Inject(method = "stopSleepInBed", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;stopSleepInBed(ZZ)V", shift = At.Shift.AFTER))
	private void mite$finishWake(boolean wakeUp, boolean updateLevel, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (self instanceof com.mite.content.MiteConsciousStateHolder holder)
			holder.mite$setConsciousState(com.mite.content.MiteConsciousState.FULLY_AWAKE);
		// uf:1462-1512 getOutOfBed：落点/朝向/挤压标志（替换宿主 AbstractBedBlock.findStandUpPosition 的现代落点）。
		// 注入点位于 super.stopSleepInBed 之后、ServerPlayer.stopSleepInBed:1320-1330 的 connection.teleport 之前
		// ⇒ 这里改的坐标会被随后那次同步带给客户端。
		if (this.mite$wakeBed != null)
			com.mite.content.MiteBedRecovery.getOutOfBed(self, this.mite$wakeBed);
		if (this.mite$wakeBed != null)
			com.mite.content.MiteSleepWakePayload.finishServerWake(self, this.mite$wakeCause, this.mite$wakeBed);
		this.mite$wakeBed = null;
		this.mite$wakeCause = null;
	}

	/**
	 * 工单 #41：**入睡信号由世界级循环驱动**（canonical {@code js:183-199}，见 {@code R196SleepCycleMixin}）——
	 * 已移除「该玩家上床成功即 {@code falling_asleep}」的旧触发（R196 要求**全体非幽灵玩家在床**且非血月）。
	 */

	/**
	 * 工单 #41：唤醒 → {@code waking_up} + S2C {@code start_waking_up}（R196 {@code jv.wakeUpPlayer:1059-1069}）。
	 */
	@Inject(method = "stopSleepInBed", at = @At("HEAD"))
	private void mite$r196WakingUp(boolean wakeUp, boolean updateLevel, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		this.mite$wakeBed = self.getSleepingPos().orElse(null);
		this.mite$wakeCause = com.mite.content.MiteSleepWakePayload.currentCause();

		if (self instanceof com.mite.content.MiteConsciousStateHolder holder) {
			com.mite.content.MiteConsciousState state = holder.mite$getConsciousState();

			if (state == com.mite.content.MiteConsciousState.FALLING_ASLEEP
					|| state == com.mite.content.MiteConsciousState.SLEEPING) {
				// canonical js:544-550：wellRested 现在由睡眠快进链在 `ticks_slept >= 6000` 时授予
				// （MiteSleepFastForward.runSleepTicks），此处不再按「唤醒时为 sleeping」近似授奖（FS-ACH-02）。
				// jv:1063-1064: all four world ages reach the client before start_waking_up.
				com.mite.content.MiteDimensionTimesPayload.send(self);
				holder.mite$setConsciousState(com.mite.content.MiteConsciousState.WAKING_UP);
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(self,
						new com.mite.content.MiteSleepSignalPayload(com.mite.content.MiteSleepSignalPayload.START_WAKING_UP));
			}
		}
	}

	/**
	 * R196 {@code uf.java:399-427}（{@code l_()} 逐 tick 床边维护）：`bed_location != null` 时按
	 * <b>hostile → digging → starving</b> 顺序处理；消息按「是否已入睡」二选一
	 * （sleeping ⇒ {@code wakeMobs}/{@code wakeHungry}，未入睡 ⇒ {@code notSafe}/{@code mobsDigging}/{@code tooHungry}），
	 * 随后 {@code wakeUpPlayer(true, …)}。
	 *
	 * <p>{@code inBed()} 按 {@code uf:1523-1524} 派生为床位存在且床方块仍在；维护在 tick HEAD
	 * 先处理缺床，再进行敌对/挖掘/饥饿检查，不引入第二状态。
	 */
	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$r196SleepWake(CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		BlockPos bed = self.getSleepingPos().orElse(null);

		if (bed == null) {
			return; // canonical `bed_location != null`
		}

		boolean sleeping = self.isSleeping();

		if (!(self.level().getBlockState(bed).getBlock() instanceof net.minecraft.world.level.block.BedBlock)) {
			self.stopSleepInBed(true, true); // uf:400-401: missing bed before any hostile/path check
		} else if (mite$hostileNearBed(self.level(), bed) != null) {
			self.sendSystemMessage(Component.translatable(sleeping ? "tile.bed.wakeMobs" : "tile.bed.notSafe"), false);
			// uf:402/409 deliberately performs a SECOND query after sending the message.
			com.mite.content.MiteSleepWakePayload.wake(self, mite$hostileNearBed(self.level(), bed));
		} else if (mite$diggingNearBed(self.level(), bed)) {
			self.sendSystemMessage(Component.translatable(sleeping ? "tile.bed.wakeMobs" : "tile.bed.mobsDigging"), false);
			self.stopSleepInBed(true, true); // wakeUpPlayer(true, null)
		} else if (mite$isStarving(self)) {
			self.sendSystemMessage(Component.translatable(sleeping ? "tile.bed.wakeHungry" : "tile.bed.tooHungry"), false);
			self.stopSleepInBed(true, true); // wakeUpPlayer(true, null)
		}
	}

	@Unique
	private static void mite$deny(ServerPlayer self, CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> cir,
			String key) {
		self.sendSystemMessage(Component.translatable(key), false);
		cir.setReturnValue(Either.left(Player.BedSleepingProblem.OTHER_PROBLEM));
	}

	/** R196 {@code jv:1038} → {@code abw.isOutdoors:5561-5778}：遮蔽 = 非户外（统一走 {@link MiteOutdoors}，
	 *  不再用本 mixin 自带的 7×7 canSeeSky 近似——后者忽略 canonical 的上方 1/2 格递归与侧向可通行路径）。 */
	@Unique
	private static boolean mite$isSheltered(Level level, BlockPos pos) {
		return !com.mite.content.MiteOutdoors.isOutdoors(level, pos);
	}

	/** R196 {@code uf.isStarving:1886-1888} = {@code getNutrition() == 0}。 */
	@Unique
	private static boolean mite$isStarving(Player self) {
		return self.getFoodData() instanceof MiteFoodData foodData && foodData.mite$stats().nutrition() == 0;
	}

	/** R196 {@code uf.isHostileEntityDiggingNearBed:1355-...} = 8×5×8 内僵尸且正在破坏方块。 */
	@Unique
	private static boolean mite$diggingNearBed(Level level, BlockPos pos) {
		for (Zombie zombie : level.getEntitiesOfClass(Zombie.class,
				new net.minecraft.world.phys.AABB(pos.getX() - 8.0, pos.getY() - 5.0, pos.getZ() - 8.0,
						pos.getX() + 8.0, pos.getY() + 5.0, pos.getZ() + 8.0))) {
			if (zombie instanceof com.mite.content.MiteGhoul || zombie instanceof com.mite.content.MiteWight) continue;
			if (zombie instanceof MiteDigger digger && digger.mite$getDigTarget() != null) {
				return true;
			}
		}

		return false;
	}
}

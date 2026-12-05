package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ang.java:27-72：沙漠限制、击杀计数衰减和高度/年龄循环。 */
@Mixin(CactusBlock.class)
public class CactusBlockMixin {
	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$r196CactusSurvival(BlockState state, LevelReader level, BlockPos pos,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		// A-73：逐项对齐 ang.isLegalAt:98-114（本方法即其宿主投影，randomTick 前置门与 canSurvive
		// 共用同一判定，避免两套合法性口径）：
		//   ① ang:99-102 只查四邻 `getNeighborBlockMaterial(...).a()` = material.isSolid()；
		//      R196 的水不是 solid ⇒ 水邻**合法**。此前多出的 `!getFluidState(neighbour).isEmpty()`
		//      会把 R196 合法的水邻仙人掌判非法（随机刻时误移除并掉落），已删除。
		//   ② ang:116-119 isLegalOn = `block_below == ba || block_below == J`，其中
		//      `aqz.ba = new ang(81)...c("cactus")`（aqz.java:121）、
		//      `aqz.J = (aos)new aos(12)...c("sand")`（aqz.java:46，aos = BlockSand）
		//      ⇒ 仅「仙人掌 / 沙」两种方块，不含沙标签的其它成员（红沙等 R196 无对应方块）。已收紧。
		//   ③ ang:103-110 new_height 由 1 起、沿下方连续仙人掌累加、>3 即非法；R196 无「上方流体」判据
		//      （1.6.4 原版也只要求上方 material 非 solid），此前多出的 `getFluidState(pos.above())`
		//      同样会误杀，已删除。
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos neighbour = pos.relative(direction);
			if (level.getBlockState(neighbour).isSolid()) {
				cir.setReturnValue(false);
				return;
			}
		}

		BlockState below = level.getBlockState(pos.below());
		if (!(below.is(Blocks.CACTUS) || below.is(Blocks.SAND))) {
			cir.setReturnValue(false);
			return;
		}

		int height = 1;
		while (level.getBlockState(pos.below(height)).is(Blocks.CACTUS)) {
			height++;
		}
		cir.setReturnValue(height <= 3);
	}


	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$cactusCycle(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		// A-73：canonical ang.updateTick:28-31 先调 super.updateTick → aqz.updateTick:1111-1113 →
		// checkIfNotLegal:1102-1109（isAlwaysLegal 短路；isLegalAt 非法则 onNotLegal:1092-1100：
		// dropBlockAsEntityItem(setWasNotLegal) 后 world.i(x,y,z) 写空气并 return true）。
		// 因而非法状态在任何 kill-count / 生长随机抽取**之前**被处理并终止本次 updateTick；
		// 端口原实现直接进入衰减/生长分支，缺失该前置检查，此处补齐。
		// 已登记差异：ang.onNotLegal:122-128 对 last_total_world_time == 0L 的区块只移除不掉落；
		// 随机刻不会落在从未 tick 过的区块上，该分支在 randomTick 路径不可达，未复刻。
		if (!state.canSurvive(level, pos)) {
			// ang.onNotLegal:122-128：区块 last_total_world_time==0 → 仅 world.i 移除不掉落。
			if (com.mite.content.MiteChunkTimeForwarding.last(level.getChunk(pos)) != 0L) {
				Block.popResource(level, pos, new ItemStack(state.getBlock()));
			}
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
			ci.cancel();
			return;
		}

		BlockPos above = pos.above();
		if (level.getBlockState(above).is(Blocks.CACTUS)) {
			ci.cancel();
			return;
		}

		// ang:37-38: decay the counter on the supporting sand.
		if (level.getRandom().nextFloat() < 0.5F) {
			com.mite.content.MiteCactusKillCount.decrement(level, pos);
			ci.cancel();
			return;
		}
		if (random.nextFloat() < 0.9F) {
			ci.cancel();
			return;
		}

		if (!mite$isDesert(level, pos)) {
			level.destroyBlock(pos, true);
			ci.cancel();
			return;
		}

		if (!level.isEmptyBlock(above) || !state.canSurvive(level, above)) {
			ci.cancel();
			return;
		}
		int height = 1;
		while (level.getBlockState(pos.below(height)).is(Blocks.CACTUS)) height++;
		int maxHeight = com.mite.content.MiteCactusGrowth.maxHeight(level,
				pos.getX(), pos.getY() - height, pos.getZ());
		int age = state.getValue(CactusBlock.AGE);
		if (height < maxHeight) {
			if (age == 15) {
				level.setBlock(above, ((CactusBlock) state.getBlock()).defaultBlockState(), 3);
				level.setBlock(pos, state.setValue(CactusBlock.AGE, 0), 4);
			} else {
				level.setBlock(pos, state.setValue(CactusBlock.AGE, age + 1), 4);
			}
		}
		ci.cancel();
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "entityInside", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
	private void mite$countKilledEntity(net.minecraft.world.entity.Entity entity,
			net.minecraft.world.damagesource.DamageSource source, float damage,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original,
			@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) net.minecraft.world.level.Level level,
			@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) BlockPos pos) {
		if (!(level instanceof ServerLevel server)) return;
		if (entity instanceof net.minecraft.world.entity.LivingEntity living
				&& !(entity instanceof net.minecraft.world.entity.player.Player)
				&& !com.mite.content.MiteCactusContact.canHarm(level, living)) return;
		// nn:1694-1696 `isCactus() && !canBeDamagedByCacti() ⇒ attackEntityFrom 返回 null`：骷髅全族
		// tr:331-333 canBeDamagedByCacti=false（立方族 EntityCubic:470-472 已由 MiteCactusContact 拦下）。
		// 免疫分支在任何随机与状态推进之前返回，故整段跳过等价。
		if (entity instanceof net.minecraft.world.entity.monster.skeleton.AbstractSkeleton) return;
		boolean alive = entity.isAlive();
		float health = entity instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : 0.0F;
		var equipment = new java.util.EnumMap<net.minecraft.world.entity.EquipmentSlot, net.minecraft.world.item.ItemStack>(
				net.minecraft.world.entity.EquipmentSlot.class);
		if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
			for (var slot : net.minecraft.world.entity.EquipmentSlot.VALUES) {
				if (slot.isArmor() || slot.getType() == net.minecraft.world.entity.EquipmentSlot.Type.HAND) {
					equipment.put(slot, living.getItemBySlot(slot).copy());
				}
			}
		}
		BlockState damageBlock = level.getBlockState(pos);
		((com.mite.content.MiteBlockDamageSource) source).mite$setBlock(level, pos,
				damageBlock.hasProperty(CactusBlock.AGE) ? damageBlock.getValue(CactusBlock.AGE) : 0);
		original.call(entity, source, damage);
		boolean lostHealth = false;
		boolean destroyed = false;
		boolean equipmentAffected = false;
		if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
			// EntityDamageResult:52-60/66-73：lost_health 仅由生命实际下降（amount > 0）置位。
			lostHealth = living.getHealth() < health;
			// EntityDamageResult:83-90：destroyed 只由攻击流程显式置位 = 命中前存活且命中后不再存活。
			destroyed = alive && !living.isAlive();
			// EntityDamageResult:105-148：护甲/手持物耐久损失与损毁（Damage:204-214 applyHeldItem/ArmorDamageResult）。
			for (var entry : equipment.entrySet()) {
				var before = entry.getValue();
				if (before.isEmpty()) continue;
				var after = living.getItemBySlot(entry.getKey());
				if (after.isEmpty() || after.getCount() < before.getCount()
						|| after.is(before.getItem()) && after.getDamageValue() > before.getDamageValue()) equipmentAffected = true;
			}
			// of:751-753：onEntityDamaged 只在 result.entityLostHealth() 时调用，奇特仙人掌的 nextInt(2)
			// 因此必须以“真的掉血”为前提，不能用更宽的 affected（护甲耐久受损时不能抽随机）。
			if (lostHealth && living instanceof com.mite.content.MiteW10CreeperCactusState creeper)
				creeper.mite$onActualCactusDamage(server, pos);
		}
		// EntityDamageResult:20-27 的负面生效集合 = knocked_back || lost_health || destroyed || 手持/护甲耐久受损或损毁。
		// 仙人掌伤害源是 nb.g（`new nb("cactus")`，无负责实体）⇒ of:687-694 的 knockBack 分支永不执行，
		// knocked_back 恒为 false；原先用位移快照代理该位会引入 canonical 不存在的判定通道，已移除。
		boolean affected = lostHealth || destroyed || equipmentAffected;
		// ang:147-149：仅 result.entityWasDestroyed() 时 tryIncrementKillCount（对活体等价于 destroyed）。
		if (alive && !entity.isAlive()) com.mite.content.MiteCactusKillCount.increment(server, pos);
		// ang:151-153：entityWasNegativelyAffected() 才记录 last_tick_harmed_by_cactus。
		if (affected && entity instanceof net.minecraft.world.entity.LivingEntity living)
			((com.mite.content.MiteCactusContactState) living).mite$recordCactusDamage(server.getGameTime());
	}

	private static boolean mite$isDesert(ServerLevel level, BlockPos pos) {
		return level.getBiome(pos).unwrapKey()
				.map(key -> key.identifier().getPath().contains("desert"))
				.orElse(false);
	}
}

package com.mite.mixin;

import com.mite.content.MiteFarmland;
import com.mite.content.MiteGrass;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.gamerules.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code aof} 农田 metadata bit 8（“已施肥”）→ 给现代 {@code FarmlandBlock} 注入布尔方块状态属性。
 *
 * <p>现代 BooleanProperty 初始枚举值为 true，因此必须显式注册未施肥默认值；
 * 只改构造默认，不重写已有方块状态。
 *
 * <p>另按 canonical {@code aof.a:65-87}（onFallenUpon）实现落地践踏：先践踏上方植物，再按湿度/施肥/
 * mobGriefing 决定是否转为泥土；与现代 {@code FarmlandBlock.fallOn} 的差异（少 size 门、湿/施肥免践踏）已对齐 canonical。
 */
@Mixin(FarmlandBlock.class)
public class FarmlandBlockMixin {
	/** aof:131-140: BlockBush above is illegal even though it is itself a growing plant. */
	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$blueberryTurnsFarmlandToDirt(BlockState state,
			net.minecraft.world.level.LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (level.getBlockState(pos.above()).getBlock() instanceof com.mite.content.MiteBlueberryBushBlock) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
	private void mite$addFertilized(StateDefinition.Builder<Block, BlockState> builder, CallbackInfo ci) {
		builder.add(MiteFarmland.FERTILIZED);
	}

	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target =
			"Lnet/minecraft/world/level/block/FarmlandBlock;registerDefaultState(Lnet/minecraft/world/level/block/state/BlockState;)V"), index = 0, require = 1)
	private BlockState mite$unfertilizedDefault(BlockState state) {
		return state.setValue(MiteFarmland.FERTILIZED, false);
	}

	/**
	 * canonical {@code aof.a:66-87}：{@code if (!(entity instanceof EntityGelatinousCube)) { if (!world.I &&
	 * world.s.nextFloat() < par6 - 0.5F) { 践踏上方 BlockPlant; 若湿/施肥 return; 非玩家且 mobGriefing 关 return;
	 * 转为泥土 } } }。
	 *
	 * <p>canonical onFallenUpon 不施加坠落伤害（伤害在实体 fall 流程另算）；现代 {@code Block.fallOn} 负责伤害，
	 * 故接管后按 {@code Block.fallOn:485-488} 补回 {@code causeFallDamage(fallDistance*(1-reduction),1,fall)}。
	 */
	@Inject(method = "fallOn", at = @At("HEAD"), cancellable = true)
	private void mite$onFallenUpon(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance,
			CallbackInfo ci) {
		if (!(level instanceof ServerLevel server)) {
			return; // canonical 仅服务端处理；客户端走原 fallOn
		}

		// R196 of.java:118-141 invokes onFallenUpon only from EntityLivingBase;
		// nn / ss (dropped items) never dispatch it. Modern Entity does, so restore
		// that caller boundary before consuming world RNG or touching plants.
		if (!(entity instanceof net.minecraft.world.entity.LivingEntity)) {
			ci.cancel();
			return;
		}

		FarmlandBlock self = (FarmlandBlock) (Object) this;
		// canonical aof.a:67：EntityGelatinousCube 不参与践踏（现代 AbstractCubeMob：Slime/MagmaCube 等）。
		if (!(entity instanceof AbstractCubeMob) && server.getRandom().nextFloat() < fallDistance - 0.5F) {
			BlockState above = server.getBlockState(pos.above());
			if (above.getBlock() instanceof VegetationBlock) {
				MiteGrass.tramplePlant(server, pos.above(), above, entity);
			}

			boolean wetOrFertilized = state.getValue(FarmlandBlock.MOISTURE) > 0
					|| MiteFarmland.isFertilized(state);
			if (!wetOrFertilized) {
				boolean canTrample = entity instanceof Player
						|| server.getGameRules().get(GameRules.MOB_GRIEFING);
				if (canTrample) {
					self.turnToBaseBlock(entity, state, server, pos);
				}
			}
		}

		entity.causeFallDamage(fallDistance * (1.0F - self.getFallDistanceReduction()), 1.0F,
				entity.damageSources().fall());
		ci.cancel();
	}
}

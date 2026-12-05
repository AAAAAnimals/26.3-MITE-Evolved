package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 恶魂（{@code tj.java:194-197}）生成判定：
 *
 * <pre>
 * getCanSpawnHere = this.ab.nextInt(20) == 0 &amp;&amp; super.getCanSpawnHere(light) &amp;&amp; this.q.r &gt; 0
 * canSpawnInShallowWater() = false  →  og:908 !world.d(bbox) 以包围盒判浸水
 * </pre>
 *
 * <p>要点：{@code nextInt(20)} **无条件先抽**（在父类判定之前），短路不改变随机流；
 * 现代 {@code Ghast.checkGhastSpawnRules} 只查难度，故本注入在 HEAD 抽完 20 面骰再按
 * 包围盒检查液体（恶魂宽高 4 ⇒ x/z ±2、y..y+4）。
 */
@Mixin(Ghast.class)
public class R196GhastSpawnMixin {
	@Inject(method = "checkGhastSpawnRules", at = @At("HEAD"), cancellable = true)
	private static void mite$r196GhastSpawnRoll(EntityType<Ghast> type, LevelAccessor level,
			EntitySpawnReason spawnReason, BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
		// tj.java:194：先抽 20 面骰（无条件消费，位置在父类判定之前）。
		boolean roll = random.nextInt(20) == 0;

		if (!roll) {
			cir.setReturnValue(false);
			return;
		}

		// tj.java:233-236 canSpawnInShallowWater()=false + og:908 !world.d(bbox)：包围盒内有液体即拒绝。
		if (mite$boxContainsLiquid(level, pos)) {
			cir.setReturnValue(false);
			return;
		}
		cir.setReturnValue(level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL);
	}

	@Inject(method = "<init>", at = @At("RETURN"))
	private void mite$r196Experience(EntityType<? extends Ghast> type, net.minecraft.world.level.Level level,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		((MobXpRewardAccessor) this).mite$setXpReward(10);
	}

	private static boolean mite$boxContainsLiquid(LevelAccessor level, BlockPos pos) {
		// tj:14 width/height=4F; abw.d scans floor(min)..ceil(max)-1, material liquids.
		for (int x = net.minecraft.util.Mth.floor(pos.getX() + 0.5 - 2.0); x < (int)Math.ceil(pos.getX() + 0.5 + 2.0); x++) {
			for (int z = net.minecraft.util.Mth.floor(pos.getZ() + 0.5 - 2.0); z < (int)Math.ceil(pos.getZ() + 0.5 + 2.0); z++) {
				for (int y = pos.getY(); y < pos.getY() + 4; y++) {
					BlockState state = level.getBlockState(new BlockPos(x, y, z));

					if (state.liquid()) {
						return true;
					}
				}
			}
		}

		return false;
	}
}

package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 花盆 metadata 12 = 枯萎木（{@code aoj.java:180} {@code isWitherwood(item) ? 12 : 10}）。
 *
 * <p>花盆里的枯萎木保留两条专属行为（R196 用同一方块 metadata 区分，端口每种内容一个 potted 方块）：
 * <ul>
 *   <li>{@code aoj.java:221-225} animateTick：{@code ant.spawnWitherwoodParticles} —— 世界随机
 *       {@code nextInt(3)+1} 颗 sacred 粒子，每颗三次 {@code nextFloat}；</li>
 *   <li>{@code aoj.java:227-232} onEntityCollidedWithBlock：活体踩入 ⇒ {@code ant.addWitherEffect}
 *       （直接重新施加凋零 200 tick / amplifier 0；不走野生植物的续期算法）。</li>
 * </ul>
 *
 * <p>放置/替换/空手行为由FlowerPotBlockMixin统一映射aoj与BlockFlowerPotMulti；空手不取出。
 */
public final class MitePottedWitherwoodBlock extends FlowerPotBlock {
	public MitePottedWitherwoodBlock(Block content, BlockBehaviour.Properties properties) {
		super(content, properties);
	}

	@Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		MiteWitherwoodBlock.spawnWitherwoodParticles(level, pos, random);
	}

	@Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
			InsideBlockEffectApplier applier, boolean precise) {
		if (level instanceof net.minecraft.server.level.ServerLevel
				&& entity instanceof net.minecraft.world.entity.LivingEntity living) {
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.WITHER, 200, 0)); // ant.addWitherEffect:112-113
		}
	}
}

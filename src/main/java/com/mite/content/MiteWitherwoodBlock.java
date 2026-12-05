package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** R196 ant metadata 1 (witherwood): a dead-bush-shaped plant that needs nether gravel below. */
public final class MiteWitherwoodBlock extends BushBlock {
	public MiteWitherwoodBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}
	@Override protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		// ant:20-22: witherwood is legal only on nether gravel (aoo subtype 1).
		return state.is(MiteBlocks.NETHER_GRAVEL);
	}

	/**
	 * canonical {@code ant.java:116-130}（{@code randomDisplayTick}，仅对枯萎木生效 ⇒ 端口落本类）：
	 * <pre>
	 * int num = world.s.nextInt(3) + 1;                      // 世界随机
	 * for (int i = 0; i < num; i++)
	 *    world.spawnParticle(EnumParticle.sacred, x + r.nextFloat(), y + r.nextFloat(), z + r.nextFloat(), 0, 0, 0);
	 * </pre>
	 * {@code bfl:2433-2434} 把该粒子构造成 {@code EntitySacredFX}（端口 {@code MiteSacredParticle}）；
	 * 三次 {@code nextFloat} 的消费顺序与 R196 一致（x、y、z 各自独立抽取）。
	 */
	@Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		spawnWitherwoodParticles(level, pos, random);
	}

	/** canonical {@code ant.java:123-131}：世界随机 nextInt(3)+1 颗 sacred 粒子，每颗三次 nextFloat（x/y/z 各自独立抽取）。 */
	public static void spawnWitherwoodParticles(Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
		// ant:124 ignores the display callback RNG: count and xyz all consume world.s.
		random = level.getRandom();
		int num = random.nextInt(3) + 1;

		for (int i = 0; i < num; i++) {
			level.addParticle(
					MiteParticles.SACRED,
					pos.getX() + random.nextFloat(),
					pos.getY() + random.nextFloat(),
					pos.getZ() + random.nextFloat(),
					0.0, 0.0, 0.0);
		}
	}

	@Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
			InsideBlockEffectApplier applier, boolean precise) {
		applyWitherwoodContact(level, entity);
	}

	/** canonical {@code ant.java:85-114}：无 wither 则 200t/amp0；已有且 amp<1 则每 interval(40>>amp) 续期，总时长不超 200t。 */
	public static void applyWitherwoodContact(Level level, Entity entity) {
		if (level instanceof ServerLevel && entity instanceof LivingEntity living) {
			MobEffectInstance wither = living.getEffect(MobEffects.WITHER);

			if (wither == null) {
				living.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 0));
			} else if (wither.getAmplifier() < 1) {
				int interval = Math.max(40 >> wither.getAmplifier(), 1);

				if (wither.getDuration() + interval <= 200) {
					living.addEffect(new MobEffectInstance(MobEffects.WITHER,
							wither.getDuration() + interval, Math.max(wither.getAmplifier(), 0)));
				}
			}
		}
	}
}

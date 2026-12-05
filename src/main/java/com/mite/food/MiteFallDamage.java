package com.mite.food;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 坠落伤害（{@code of.b(float fall_distance):1032-1113}）。
 *
 * <p>公式：{@code damage = fall_distance - 2.5F - (跳跃提升等级+1)}；{@code damage *= 2.0F}；
 * 若 ≥1 则按落地方块 {@code getCushioning} 缓冲（含雪层上方/下方累加、上限 1）：
 * {@code damage -= cushioning*10; damage *= 1-cushioning}；蜘蛛类再乘 0.25（木蜘蛛）/0.5（其余）；
 * 落地前伤害 &gt; 4 且落在玻璃或（雪且下方空气）时破坏该方块并把伤害封顶 5；最终 ≥1 才造成伤害。
 *
 * <p>缓冲系数 {@code aqz.setCushioning} 精确值：海绵 {@code aqz.Q}=1.0、羊毛 {@code aqz.ag}=0.8、
 * 雪块 {@code aqm}=0.8、雪层 {@code arf.getCushioning=0.2×层数}、床 {@code aqz.X}=0.6、
 * 树叶 {@code aoz}=0.8、沙 {@code aqz.J}=0.4、耕地 {@code aof}=0.4、干草 {@code aqz.cB(aor)}=0.4、
 * 草/泥土/树苗/草丛/枯灌木/庄稼 {@code aon/anx/aqi/aqv/ant/anr}=0.2；灵魂沙 {@code aqn}=0.4。
 * 巨型蘑菇 {@code aou}=0.4。其余（石/玻璃/砂砾等）默认 0。
 *
 * <p>落脚选择按 {@code nn.getBlockRestingOn3} 的碰撞界合并、格序及严格距离择优；
 * 落地材质声独立于最终伤害，重伤标记写入现有 attachment。
 */
public final class MiteFallDamage {
	private MiteFallDamage() {
	}

	/** R196 {@code aqz.getCushioning(metadata)} 的现代方块映射。 */
	public static float cushioningFor(BlockState state) {
		if (state.is(Blocks.SPONGE)) {
			return 1.0F; // aqz.Q
		}

		if (state.is(BlockTags.WOOL)) {
			return 0.8F; // aqz.ag
		}

		if (state.is(Blocks.SNOW)) {
			// arf.getCushioning = 0.2F * getDepth(metadata)；现代雪层 LAYERS 1..8 即 depth。
			return 0.2F * state.getValue(SnowLayerBlock.LAYERS);
		}

		if (state.is(Blocks.SNOW_BLOCK)) {
			return 0.8F; // aqm
		}

		if (state.is(BlockTags.BEDS)) {
			return 0.6F; // aqz.X
		}

		if (state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
				|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES)) {
			return 0.8F; // aoz metadata 0..3
		}

		if (state.is(Blocks.SAND) || state.is(Blocks.SOUL_SAND)) {
			return 0.4F; // aqz.J / aqn:5
		}

		if (state.is(Blocks.FARMLAND) || state.is(Blocks.HAY_BLOCK)) {
			return 0.4F; // aof / aqz.cB(aor)
		}

		if (state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK)
				|| state.is(Blocks.OAK_SAPLING) || state.is(Blocks.SPRUCE_SAPLING)
				|| state.is(Blocks.BIRCH_SAPLING) || state.is(Blocks.JUNGLE_SAPLING)
				|| state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)
				|| state.is(Blocks.DEAD_BUSH) || state.is(com.mite.content.MiteBlocks.WITHERWOOD)
				|| state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)
				|| state.is(com.mite.content.MiteBlocks.ONIONS) || state.is(com.mite.content.MiteBlocks.ONIONS_DEAD)
				|| state.is(com.mite.content.MiteBlocks.WHEAT_DEAD) || state.is(com.mite.content.MiteBlocks.CARROTS_DEAD)
				|| state.is(com.mite.content.MiteBlocks.POTATOES_DEAD)) {
			return 0.2F; // aon/anx/aqi/aqv/ant/anr and its four crop subclasses
		}

		// aou:7-11：**所有**巨型蘑菇方块（盖/棱 `brown_mushroom_block` / `red_mushroom_block`
		// 与菌柄 `mushroom_stem`）构造即 setCushioning(0.4F)。
		if (state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.RED_MUSHROOM_BLOCK)
				|| state.is(Blocks.MUSHROOM_STEM)) {
			return 0.4F;
		}

		return 0.0F;
	}

	/** nn.getBlockRestingOn3:2642-2685, including axis order and strict distance tie. */
	public static BlockPos restingBlock(LivingEntity self) {
		if (!self.onGround() || self.isPassenger()) return null;
		var box = self.getBoundingBox();
		var context = net.minecraft.world.phys.shapes.CollisionContext.of(self);
		BlockPos selected = null;
		double highestMaxY = 0.0;
		double shortestDistanceSquared = 0.0;
		for (int x = net.minecraft.util.Mth.floor(box.minX); x <= net.minecraft.util.Mth.ceil(box.maxX) - 1; x++) {
			for (int z = net.minecraft.util.Mth.floor(box.minZ); z <= net.minecraft.util.Mth.ceil(box.maxZ) - 1; z++) {
				for (int y = net.minecraft.util.Mth.floor(box.minY) - 1; y <= net.minecraft.util.Mth.ceil(box.maxY) - 1; y++) {
					BlockPos pos = new BlockPos(x, y, z);
					var shape = self.level().getBlockState(pos).getCollisionShape(self.level(), pos, context);
					if (shape.isEmpty()) continue;
					double maxY = shape.bounds().maxY + y; // aqz.getCollisionBoundsCombined, world coordinates
					if (maxY != box.minY) continue;
					double dx = x + 0.5 - self.getX();
					double dz = z + 0.5 - self.getZ();
					double distanceSquared = dx * dx + dz * dz;
					if (selected == null || maxY > highestMaxY) {
						selected = pos;
						highestMaxY = maxY;
						shortestDistanceSquared = distanceSquared;
					} else if (maxY == highestMaxY && distanceSquared < shortestDistanceSquared) {
						selected = pos;
						shortestDistanceSquared = distanceSquared;
					}
				}
			}
		}
		return selected;
	}

	/** of:998-1015; both snow materials include the block below, including an air +1. */
	private static float combinedCushioning(LivingEntity self, BlockPos landed, BlockState state) {
		float cushioning = cushioningFor(state);
		if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK)) {
			BlockState below = self.level().getBlockState(landed.below());
			cushioning += below.isAir() ? 1.0F : cushioningFor(below);
		}
		cushioning += cushioningFor(self.level().getBlockState(landed.above()));
		if (cushioning > 1.0F) cushioning = 1.0F;
		return cushioning;
	}

	/** of.calcFallDamage:982-1030. The horse consumes the post-cushioning float directly. */
	public static float[] calculateR196(LivingEntity self, float distance) {
		float[] damages = new float[2];
		if (!(distance < 0.5F)) {
			MobEffectInstance jumpBoost = self.getEffect(MobEffects.JUMP_BOOST);
			float jumpResistance = jumpBoost != null ? jumpBoost.getAmplifier() + 1 : 0.0F;
			float damage = distance - 2.5F - jumpResistance;
			float before = damage;
			damage *= 2.0F;
			BlockPos landed = restingBlock(self);
			if (damage >= 1.0F) {
				if (landed != null) {
					float cushioning = combinedCushioning(self, landed, self.level().getBlockState(landed));
					damage -= cushioning * 10.0F;
					damage *= 1.0F - cushioning;
				}
				if (self instanceof net.minecraft.world.entity.monster.spider.Spider) {
					damage *= self instanceof com.mite.content.MiteWoodSpider ? 0.25F : 0.5F;
				}
				damages[0] = before;
				damages[1] = damage;
			}
		}
		return damages;
	}

	/** R196 {@code of.b(float)}：返回是否造成了坠落伤害。 */
	public static boolean applyR196(LivingEntity self, ServerLevel level, double fallDistance, DamageSource source) {
		// nn.b(float):1358-1361 runs before of.b, even when this body will take no damage.
		float distance = (float) fallDistance;
		var passenger = self.getFirstPassenger();
		if (passenger != null) {
			passenger.causeFallDamage(distance, 1.0F, source);
		}
		if (distance < 0.5F) {
			return false;
		}

		MobEffectInstance jumpBoost = self.getEffect(MobEffects.JUMP_BOOST);
		float jumpResistance = jumpBoost != null ? jumpBoost.getAmplifier() + 1 : 0.0F;

		float damage = (float) fallDistance - 2.5F - jumpResistance;
		float damageBeforeCushioning = damage;
		damage *= 2.0F;

		BlockPos landed = restingBlock(self);
		BlockState landedState = landed == null ? Blocks.AIR.defaultBlockState() : level.getBlockState(landed);
		boolean damaged = false;

		if (damage >= 1.0F) {
			if (landed != null) {
				float cushioning = combinedCushioning(self, landed, landedState);
				damage -= cushioning * 10.0F;
				damage *= 1.0F - cushioning;
			}

			if (self instanceof net.minecraft.world.entity.monster.spider.Spider) {
				damage *= self instanceof com.mite.content.MiteWoodSpider ? 0.25F : 0.5F;
			}

			// R196：damage_before_cushioning > 4 且落在玻璃 或（雪 且下方空气）→ 破坏方块并封顶 5。
			if (damageBeforeCushioning > 4.0F && landed != null
					&& (landedState.is(Blocks.GLASS)
							|| landedState.is(Blocks.SNOW_BLOCK) && level.isEmptyBlock(landed.below()))) {
				level.destroyBlock(landed, true);
				if (damage > 5.0F) {
					damage = 5.0F;
				}
			}

			if (damage >= 1.0F) {
				// R196 of:1094-1097：掉落伤害 ≥ 最大生命的一半 → 置 has_taken_massive_fall_damage（死亡掉落门）。
				if (damage >= self.getMaxHealth() * 0.5F) {
					self.setAttached(com.mite.content.MiteAttachments.MASSIVE_FALL_DAMAGE, true);
				}

				level.playSound(null, self.getX(), self.getY(), self.getZ(),
						damage > 4.0F ? SoundEvents.GENERIC_BIG_FALL : SoundEvents.GENERIC_SMALL_FALL,
						net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.0F);
				self.hurtServer(level, source, damage);
				damaged = true;
			}
		}

		// of:1104-1110: independent of damage after cushioning, using the selected block snapshot.
		if (landed != null) {
			float volume = self instanceof net.minecraft.world.entity.player.Player
					? Math.min(distance * 0.1F, 1.0F) : Math.min(distance * 0.2F, 2.0F);
			level.playSound(null, self.getX(), self.getY(), self.getZ(),
					landedState.getSoundType().getStepSound(), self.getSoundSource(), volume, 1.0F);
		}
		// ry:149-152: inspect the current passenger only after the superclass fall/death path.
		if (self instanceof net.minecraft.world.entity.animal.pig.Pig && distance > 5.0F
				&& self.getFirstPassenger() instanceof net.minecraft.server.level.ServerPlayer rider) {
			com.mite.content.MiteAchievementGrant.grant(rider,
					com.mite.content.MiteAchievement.byStatId(com.mite.content.MiteAchievement.STAT_ID_BASE + 15));
		}
		return damaged;
	}
}

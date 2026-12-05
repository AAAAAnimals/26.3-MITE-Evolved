package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * tm.isValidLightLevel:189-219 plus exact species front gates.
 * Natural calls perform=true before came_from_spawner is assigned; species overloads preserve that distinction.
 * Saved SKY is tested first against nextInt(32); dry/non-blood queries set the shared one-shot state;
 * world.n is executed before the optional thunder>0.9 save/set10/n/restore sequence; last draw uses 8 or 5.
 * W07R196Light supplies canonical query order/domain/provider math. Host light storage/propagation and
 * absent Overworld column identities remain explicit source dependencies, not verified equivalences.
 * Unknown canonical rainfall is NaN (port-only sentinel), with no inferred dry or modern downfall substitution.
 */
public final class MiteSpawnLight {
	private MiteSpawnLight() {
	}

	/** Species override portion only; caller must still execute og:878-909 once, after this gate. */
	public static boolean handlesR196SpeciesRules(net.minecraft.world.entity.Mob mob) {
		return mob instanceof MiteEarthElemental || mob instanceof MiteFireElemental || mob instanceof MiteGelatinousCube;
	}

	/** Canonical EntityEarthElemental:80-100, EntityFireElemental:180, EntityCubic:402-406. */
	public static boolean passesR196SpeciesRules(net.minecraft.world.entity.Mob mob, ServerLevelAccessor level,
			boolean performLightCheck) {
		return passesR196SpeciesRules(mob, level, performLightCheck,
				mob.getAttached(MiteAttachments.SPAWNER_ORIGIN) != null);
	}

	/**
	 * Canonical EntityEarthElemental:80-100, EntityFireElemental:180, EntityCubic:402-406.
	 *
	 * <p><b>刷怪笼来源的光照门（tm:189-191，2026-10-27 第 6 批收窄）</b>：canonical 不是「来自刷怪笼
	 * 就无条件合法」，而是
	 * <pre>
	 * public static boolean isValidLightLevel(og e) {          // tm.java:189
	 *    if (e.came_from_spawner) {                             // tm.java:190
	 *       return e.getChanceOfCatchingFireFromSunlightThisTick() == 0.0F;   // tm.java:191
	 *    }
	 *    ... 光照数学（:194-219）...
	 * }
	 * </pre>
	 * 而 {@code og.getChanceOfCatchingFireFromSunlightThisTick():565-585} 只在
	 * {@code catchesFireInSunlight() && q.v()（白天）&& !戴着盔甲头盔 && !isInRain() && 头顶见天 &&
	 * brightness > 0.5F} 时返回非零，否则恒 0。
	 * 因此本类的两支（土元素 :67-71、明胶 :76-80）都改用 {@link #spawnerSpawnIsLightLegal} ——
	 * 「来自刷怪笼 ⇒ 合法」仅在**该族此刻自燃概率为 0** 时成立；对 undead 族（骷髅血统 tn/tr、
	 * 僵尸血统 tw 等受阳光自燃管辖者）在白天露天下会正确地落到 {@code false}，与 canonical 一致。
	 * 当前本方法只服务土元素/火元素/明胶三族（{@link #handlesR196SpeciesRules}），它们都不是 undead，
	 * 自燃概率恒 0 ⇒ 行为与此前的 {@code cameFromSpawner ||} 完全相同（无回归）；收窄的意义是让这三族之外
	 * 若将来接入同一门时不再无条件放行。
	 */
	public static boolean passesR196SpeciesRules(net.minecraft.world.entity.Mob mob, ServerLevelAccessor level,
			boolean performLightCheck, boolean cameFromSpawner) {
		BlockPos feet = BlockPos.containing(mob.getX(), mob.getBoundingBox().minY, mob.getZ());
		if (mob instanceof MiteEarthElemental earth) {
			var below = level.getBlockState(feet.below());
			// MOB-AUDIT P1-1：canonical `isValidBlock` 是多态的（石材族 vs 黏土傀儡仅黏土），
			// 交给实体自身判定，避免「黏土上刷不出、石上反而能刷」。
			if (!earth.acceptsSpawnBlockBelow(below.getBlock())) return false;
			return level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
					&& (!performLightCheck || spawnerSpawnIsLightLegal(mob, cameFromSpawner)
						|| level.getLevel().dimension().equals(Level.NETHER)
						|| isValidLightLevel(level, feet, mob.getRandom()));
		}
		if (mob instanceof MiteFireElemental) {
			// canonical EntityFireElemental:179-182 i_() 恒 true ⇒ 完全跳过光照门（与刷怪笼来源无关）。
			return level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL;
		}
		if (mob instanceof MiteGelatinousCube cube) {
			if (cube.isAcidic() && !level.getBlockState(feet.below()).is(net.minecraft.world.level.block.Blocks.STONE)) return false;
			return !performLightCheck || spawnerSpawnIsLightLegal(mob, cameFromSpawner)
					|| isValidLightLevel(level, feet, mob.getRandom());
		}
		return true;
	}

	/**
	 * canonical {@code tm.java:189-191}：刷怪笼来源的实体「合法光照」= 本 tick 自燃概率为 0。
	 *
	 * <p>逐项等价性：{@code came_from_spawner} ↔ {@code MiteAttachments.SPAWNER_ORIGIN != null}
	 * （{@code og:31} + NBT {@code og:336-337/397-398} 持久，置位见 {@code abn:85} /
	 * {@code og.setSpawnBlock:1499-1505}）；{@code getChanceOfCatchingFireFromSunlightThisTick()}
	 * ↔ {@link MiteSunlightIgnition#chanceOfCatchingFireFromSunlightThisTick}
	 * （{@code og:565-585}，客户端按 canonical 走 setErrorMessage 后返回 0）。
	 * 非刷怪笼来源一律返回 false，让调用方继续走 {@link #isValidLightLevel}（{@code tm:194-219}）。
	 */
	private static boolean spawnerSpawnIsLightLegal(net.minecraft.world.entity.Mob mob, boolean cameFromSpawner) {
		if (!cameFromSpawner) return false;
		return MiteSunlightIgnition.chanceOfCatchingFireFromSunlightThisTick(mob) == 0.0F;
	}

	/** tm:194-219. Species/came-from-spawner short-circuits remain in the overloads above. */
	public static boolean isValidLightLevel(ServerLevelAccessor level, BlockPos pos, RandomSource random) {
		ServerLevel world = level.getLevel();
		// Material-liquid increments only the light sample; open-sky still uses the entity feet column.
		BlockPos lightPos = level.getBlockState(pos).liquid() ? pos.above() : pos;
		int x = lightPos.getX(), y = lightPos.getY(), z = lightPos.getZ();
		if (W07R196Light.storedLight(world, LightLayer.SKY, x, y, z) > random.nextInt(32)) return false;

		float rainfall = W07R196Light.canonicalRainfall(world, pos.getX(), pos.getZ());
		boolean bloodMoon = MiteMoon.isBloodMoon(world.getOverworldClockTime(), false);
		if (rainfall == 0.0F && !bloodMoon) W07R196Light.ignoreRainAndThunderForNextSample(world);
		// The first n() is mandatory: it may consume the global flag in a different neighbor than the recheck.
		int blv = W07R196Light.combinedLight(world, x, y, z);
		if (world.getThunderLevel(1.0F) > 0.9 && (rainfall > 0.0F || bloodMoon)) {
			int saved = W07R196Light.skyDarken(world);
			W07R196Light.setSkyDarken(world, 10);
			blv = W07R196Light.combinedLight(world, x, y, z);
			W07R196Light.setSkyDarken(world, saved);
		}
		boolean underOpenSky = world.dimension().equals(Level.OVERWORLD)
				&& MiteOutdoors.columnSeesSky(world, pos);
		return blv <= random.nextInt(underOpenSky ? 8 : 5);
	}
}

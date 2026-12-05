package com.mite.content;

import java.util.random.RandomGenerator;

/** aoo.dropBlockAsEntityItem:11-78。只抽原掉落种类，不提前合并概率或改变随机调用顺序。 */
public final class MiteGravelDrops {
	public enum Drop { GRAVEL, FLINT, FLINT_CHIP, COPPER_NUGGET, SILVER_NUGGET, GOLD_NUGGET,
		OBSIDIAN_SHARD, EMERALD_SHARD, DIAMOND_SHARD, MITHRIL_NUGGET, ADAMANTIUM_NUGGET, QUARTZ_SHARD }
	private MiteGravelDrops() { }
	public static Drop roll(RandomGenerator random, int metadata, boolean exploded, boolean harvestedByPlayer, int fortune) {
		if (metadata == 1 || exploded || !harvestedByPlayer) return Drop.GRAVEL;
		if (fortune > 3) fortune = 3;
		if (random.nextInt(12 - fortune * 2) > 2) return Drop.GRAVEL;
		Drop drop;
		if (random.nextInt(3) > 0) drop = random.nextInt(16) == 0 ? Drop.FLINT : Drop.FLINT_CHIP;
		else if (random.nextInt(3) > 0) drop = Drop.COPPER_NUGGET;
		else if (random.nextInt(3) > 0) drop = Drop.SILVER_NUGGET;
		else if (random.nextInt(3) > 0) drop = Drop.GOLD_NUGGET;
		else if (random.nextInt(3) > 0) drop = Drop.OBSIDIAN_SHARD;
		else if (random.nextInt(3) > 0) drop = Drop.EMERALD_SHARD;
		else if (random.nextInt(3) > 0) drop = Drop.DIAMOND_SHARD;
		else if (random.nextInt(3) > 0) drop = Drop.MITHRIL_NUGGET;
		else drop = Drop.ADAMANTIUM_NUGGET;
		if (metadata == 2) return switch (drop) {
			case COPPER_NUGGET, SILVER_NUGGET, MITHRIL_NUGGET, ADAMANTIUM_NUGGET -> Drop.GOLD_NUGGET;
			case OBSIDIAN_SHARD, EMERALD_SHARD, DIAMOND_SHARD -> Drop.QUARTZ_SHARD;
			default -> drop;
		};
		return drop;
	}
}

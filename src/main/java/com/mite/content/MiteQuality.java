package com.mite.content;

import java.util.List;

/**
 * R196 物品品质（{@code EnumQuality.java:3-11}），数值与序完全照搬。
 *
 * <p>{@code durability_modifier} 为耐久倍率（R196 {@code getDurabilityModifier:29-31}）。
 * 各辅助方法对应 {@code EnumQuality} 同名方法。
 */
public enum MiteQuality {
	WRETCHED("wretched", "Wretched Quality", 0.5F),
	POOR("poor", "Poor Quality", 0.75F),
	AVERAGE("average", "Average Quality", 1.0F),
	FINE("fine", "Fine Quality", 1.5F),
	EXCELLENT("excellent", "Excellent Quality", 2.0F),
	SUPERB("superb", "Superb Quality", 2.5F),
	MASTERWORK("masterwork", "Masterwork", 3.0F),
	LEGENDARY("legendary", "Legendary", 3.5F);

	private final String unlocalizedName;
	private final String descriptor;
	private final float durabilityModifier;

	MiteQuality(String unlocalizedName, String descriptor, float durabilityModifier) {
		this.unlocalizedName = unlocalizedName;
		this.descriptor = descriptor;
		this.durabilityModifier = durabilityModifier;
	}

	/** R196 {@code ey:211} 以**序**（byte）持久化品质；null（未设置）由组件缺省表示。 */
	public static final com.mojang.serialization.Codec<MiteQuality> CODEC = com.mojang.serialization.Codec.BYTE
			.xmap(b -> get(b & 7), q -> (byte) q.ordinal());

	public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, MiteQuality> STREAM_CODEC =
			net.minecraft.network.codec.ByteBufCodecs.VAR_INT.map(i -> get(i & 7), MiteQuality::ordinal);

	/** R196 {@code EnumQuality.get(int)}。 */
	public static MiteQuality get(int ordinal) {
		return values()[ordinal];
	}

	public String getDescriptor() {
		return this.descriptor;
	}

	public float getDurabilityModifier() {
		return this.durabilityModifier;
	}

	public boolean isAverage() {
		return this == AVERAGE;
	}

	public boolean isLowerThan(MiteQuality quality) {
		return this.ordinal() < quality.ordinal();
	}

	public boolean isHigherThan(MiteQuality quality) {
		return this.ordinal() > quality.ordinal();
	}

	public boolean isAverageOrLower() {
		return this.ordinal() <= AVERAGE.ordinal();
	}

	public boolean isAverageOrHigher() {
		return this.ordinal() >= AVERAGE.ordinal();
	}

	public static MiteQuality getHighestQuality() {
		return get(values().length - 1);
	}

	public static MiteQuality getLowest(MiteQuality first, MiteQuality second) {
		return first.isLowerThan(second) ? first : second;
	}

	public static MiteQuality getLowest(List<MiteQuality> list) {
		if (list.isEmpty()) {
			return null;
		}

		MiteQuality lowest = list.get(0);

		for (int i = 1; i < list.size(); i++) {
			lowest = getLowest(list.get(i), lowest);
		}

		return lowest;
	}

	public static MiteQuality getHighest(MiteQuality first, MiteQuality second) {
		return first.isHigherThan(second) ? first : second;
	}

	public static MiteQuality getHighest(List<MiteQuality> list) {
		if (list.isEmpty()) {
			return null;
		}

		MiteQuality highest = list.get(0);

		for (int i = 1; i < list.size(); i++) {
			highest = getHighest(list.get(i), highest);
		}

		return highest;
	}

	public MiteQuality getNextLower() {
		return get(Math.max(this.ordinal() - 1, 0));
	}

	public String getUnlocalizedName() {
		return this.unlocalizedName;
	}

	/** R196 {@code ye.getQuality()}。 */
	public static MiteQuality of(net.minecraft.world.item.ItemStack stack) {
		return stack.get(MiteComponents.QUALITY);
	}

	/** R196 {@code ye.setQuality(EnumQuality)}。 */
	public static void set(net.minecraft.world.item.ItemStack stack, MiteQuality quality) {
		stack.set(MiteComponents.QUALITY, quality);
	}
}

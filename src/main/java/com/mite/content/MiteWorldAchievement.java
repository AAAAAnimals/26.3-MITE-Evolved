package com.mite.content;

import net.minecraft.nbt.CompoundTag;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * R196 世界成就记录（canonical {@code WorldAchievement.java:1-27}）——工单 #38。
 *
 * <p>字段：{@code username} / {@code achievement}（{@code ko}）/ {@code day}；NBT 键
 * {@code "username"}(String) / {@code "stat_id"}(int，{@code ko.e} = {@code 5242880+id}) / {@code "day"}(int)。
 */
public record MiteWorldAchievement(MiteAchievement achievement, String username, int day) {
	/** 存档用 Codec（键名与 {@link #toNbt()} 一致）。 */
	public static final Codec<MiteWorldAchievement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.fieldOf("stat_id").forGetter(MiteWorldAchievement::statId),
			Codec.STRING.fieldOf("username").forGetter(MiteWorldAchievement::username),
			Codec.INT.fieldOf("day").forGetter(MiteWorldAchievement::day))
			.apply(instance, MiteWorldAchievement::new));

	public int statId() {
		return this.achievement == null ? 0 : this.achievement.statId();
	}

	public MiteWorldAchievement(int statId, String username, int day) {
		this(MiteAchievement.byStatId(statId), username, day);
	}

	/** R196 {@code WorldAchievement.getAsNBTTagCompound:20-26}。 */
	public CompoundTag toNbt() {
		CompoundTag nbt = new CompoundTag();
		nbt.putString("username", this.username);
		nbt.putInt("stat_id", this.achievement == null ? 0 : this.achievement.statId());
		nbt.putInt("day", this.day);
		return nbt;
	}

	/** R196 {@code WorldAchievement(by nbt):16-18}。 */
	public static MiteWorldAchievement fromNbt(CompoundTag nbt) {
		return new MiteWorldAchievement(nbt.getIntOr("stat_id", 0), nbt.getString("username").orElse(""),
				nbt.getIntOr("day", 0));
	}
}

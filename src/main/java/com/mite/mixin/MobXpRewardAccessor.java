package com.mite.mixin;

import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 访问 {@code Mob.xpReward}（26.3 {@code Mob.java:129 protected int xpReward}）。
 *
 * <p>用于替换在**子类 mixin**上对继承字段的 `@Shadow`（26.3 下解析失败：
 * `InvalidMixinException: Found a remappable @Shadow annotation on xpReward`）——
 * accessor 直接挂在**声明类** {@code Mob} 上，稳定可解析。
 */
@Mixin(Mob.class)
public interface MobXpRewardAccessor {
	@Accessor("xpReward")
	int mite$getXpReward();

	@Accessor("xpReward")
	void mite$setXpReward(int value);
}

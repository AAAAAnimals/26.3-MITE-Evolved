package com.mite.content;

import net.minecraft.world.entity.LivingEntity;

/**
 * R196 鱿鱼的 {@code target} 字段（canonical {@code sc.java:16}）在现代鱿鱼上不存在：目标由
 * {@link MiteSquidPredationGoal} 以 Goal 形式维护（SF-0057）。本接口把它暴露给需要读「当前目标」的消费者
 * ——首个消费者是船的 squid 撞船链（canonical {@code sq.java:475-500} 调
 * {@code sc.canDestroyBoatOnCollision(boat)}，其定义就是 {@code this.target == boat}，见 {@code sc.java:286-288}）。
 */
public interface MiteSquidPrey {
	LivingEntity mite$getPrey();

	void mite$setPrey(LivingEntity prey);

	net.minecraft.world.phys.Vec3 mite$getMovementVector();

	void mite$setMovementVector(net.minecraft.world.phys.Vec3 movement);

	boolean mite$getCachedWater();
}

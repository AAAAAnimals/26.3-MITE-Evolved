package com.mite.mixin;

import com.mite.content.MiteLeash;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * R196 拴绳：生物侧（canonical {@code on.java:382-426}）。
 *
 * <p>现代默认值在 {@code Leashable.java:181-187}（断裂 12、弹性 6）与 {@code :208-225}
 * （扳手力矩 + 相对速度 0.11 传递）；R196 是断裂 10、&gt;6 才推、推力为「分量归一 × 绝对值 × 0.4」、
 * 无扭矩/速度传递，且距离度量为**位置（脚部）**欧氏距离（{@code nn.d(nn):1527-1530}）而非 bbox 中心。
 *
 * <p>本 mixin 覆写四个 default 方法（成为 {@code Mob} 的方法，优先于接口默认实现）：
 * 断裂距离、距离度量、弹性推挤、断裂行为（播 {@code random.pop}）。
 *
 * <p>{@code Mob} 自己实现了 {@code leashTooFarBehaviour()}（{@code Mob.java:1282-1284}，转发
 * {@code Leashable.super}），因此该方法是「改写既有方法」，在本仓的
 * {@code mite.mixins.json:overwrites.requireAnnotations=true} 下必须标 {@link Overwrite}；
 * 其余三个只存在于 {@code Leashable} 默认实现、{@code Mob} 未声明，属新增方法，无需注解。
 */
@Mixin(Mob.class)
public abstract class R196LeashMixin {
	public double leashSnapDistance() {
		return 10.0; // canonical on:417
	}

	public double leashDistanceTo(Entity entity) {
		return MiteLeash.feetDistance((Entity) (Object) this, entity); // canonical nn:1527-1530
	}

	public boolean checkElasticInteractions(Entity leashHolder, Leashable.LeashData leashData) {
		Entity self = (Entity) (Object) this;
		MiteLeash.applyCanonicalPush(self, leashHolder, MiteLeash.feetDistance(self, leashHolder));
		return false; // canonical 无 onElasticLeashPull（不累计坠落距离）、无 closeRange 行为
	}

	@Overwrite
	public void leashTooFarBehaviour() {
		MiteLeash.snap((Entity) (Object) this);
	}
}

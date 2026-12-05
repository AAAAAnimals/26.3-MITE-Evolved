package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.monster.cubemob.Slime;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MOB-AUDIT（2026-10-29，元素/凝胶族链 P2）：史莱姆/岩浆怪的移速。
 *
 * <pre>
 * canonical EntityCubic（史莱姆基类）不覆写 az()、没有 setSize 改速 ⇒ 取 of.az() 默认 0.1F；
 * canonical tl.java:9-11（岩浆怪）  protected void az() { super.az(); this.a(tp.d).a(0.2F); }
 * </pre>
 *
 * <p>26.3 {@code AbstractCubeMob#setSize(int,boolean)}（{@code AbstractCubeMob.java:78-91}）每次都把
 * {@code MOVEMENT_SPEED} 写成 {@code 0.2F + 0.1F * size}，覆盖构造期的 {@code createAttributes}
 * （{@code Slime} 甚至没有 {@code createAttributes}，其属性表继承自 {@code Mob}）——所以两处 {@code createAttributes}
 * 的 {@code @ModifyReturnValue} 注入对 {@code Slime} 无目标、对 {@code MagmaCube} 也会被 {@code setSize} 覆盖。
 * 这里改为在 {@code setSize} 末尾按具体物种改回常量。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(AbstractCubeMob.class)
public abstract class R196CubeAttributesMixin {

	@Inject(method = "setSize", at = @At("RETURN"))
	private void mite$r196CubeSpeed(int size, boolean updateHealth, CallbackInfo ci) {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;

		if (self instanceof MagmaCube) {
			self.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.2F); // tl.java:11
		} else if (self instanceof Slime) {
			self.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.1F); // of.az() 默认
		}
	}
}

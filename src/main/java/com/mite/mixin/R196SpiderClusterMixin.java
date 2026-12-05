package com.mite.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.spider.Spider;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 {@code bv()}（一次生成回合内的「组上限」）：canonical 基类 {@code og.bv():916-918} = 4，
 * 逐族覆写里 26.3 没有对应默认值的是 Creeper 族（{@code tf.bv():180-182} = 2）。
 *
 * <p>覆盖判定用宿主类型而非 MITE 子类：
 * <ul>
 *   <li>{@code Creeper}：{@code nt.java:176 a(tf.class, "Creeper", 50, 894731, 0)} 证明 {@code tf} 就是原版苦力怕；
 *       canonical {@code EntityInfernalCreeper extends tf}、端口 {@code MiteInfernalCreeper extends Creeper}
 *       ⇒ {@code instanceof Creeper} 一并覆盖，不另写 Infernal 分支。</li>
 *   <li>{@code Spider}：canonical {@code EntityArachnid → tm → on → og} 无 {@code bv()} 覆写 ⇒ 取
 *       {@code og.bv():916-918} 的 4；26.3 {@code Spider} 默认亦 4，此处显式声明以免宿主默认值漂移。</li>
 * </ul>
 *
 * <p>现代 {@code Mob.getMaxSpawnClusterSize():820-822} 默认 4：Creeper 不改写时成组密度是 R196 的 2 倍
 * （R196 上限 2）。{@code bv()} 是「组上限」，与 {@code aci:110-123} 的类别上限（{@code oh.a.b()=50}）
 * 是两层独立门（canonical 也是叠加，见 W03/F-0508-spawn-cap-audit.md）。
 */
@Mixin(Mob.class)
public class R196SpiderClusterMixin {
	@ModifyReturnValue(method = "getMaxSpawnClusterSize", at = @At("RETURN"))
	private int mite$r196ClusterSize(int original) {
		Mob self = (Mob) (Object) this;

		if (self instanceof Creeper) {
			return 2;   // R196 tf.bv():180-182（nt:176 注册名 "Creeper"；InfernalCreeper 同族继承）
		}

		if (self instanceof Spider) {
			return 4;   // R196 og.bv():916-918（蜘蛛链无覆写）
		}

		return original;
	}
}

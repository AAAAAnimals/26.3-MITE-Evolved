package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * of.getExperienceValue:2521-2523. Species-specific overrides run before this base fallback.
 *
 * <p>priority = 1100 是必须的，不是随手挑的：{@code R196WitchAndPigmanExperienceMixin}
 * （{@code @Mixin(Mob.class)}，默认 priority 1000）在同一个
 * {@code getBaseExperienceReward} 的 HEAD 上对女巫 20 / 僵尸猪灵 15 / 铁傀儡 20 /
 * 土元素 15 / 火元素 15 直接 setReturnValue（canonical {@code of:2521} 基值 + 各物种覆写，
 * 见 {@code tv:347}、{@code tn:179}）。Mixin 的注入语义是「后应用的 mixin 的注入插在最前」
 * （树内 {@code R196MassiveFallDropMixin} 注释亦按此推理），因此**数字更大 ⇒ 先应用 ⇒ 注入
 * 更靠后 ⇒ 更晚执行**。本类原先写 900，会先于 1000 的同类 HEAD 注入执行并抢先取消，
 * 让上面五个物种退回 {@code xpReward}（女巫/僵尸猪灵/铁傀儡只剩宿主默认值），是真实偏差。
 * 提到 1100 后：1000 的先跑，命中五物种即取消并返回 canonical 值；未命中的生物走本类的
 * {@code xpReward} 兜底，两条路径都保留。</p>
 *
 * <p>同一注入点上的第二个必需动作（W08 接管审计发现、主窗 m02164 裁定）：Mixin 让同一
 * 注入点的多个处理体**共享同一个 {@code CallbackInfoReturnable} 依次调用**，因此光靠
 * priority 排序不够——若 1000（女巫/僵尸猪灵/铁傀儡/土元素/火元素）先命中并
 * {@code setReturnValue}，本类的处理体仍会被调用，再写一次 {@code xpReward} 就把 canonical
 * 值覆盖掉了。按 {@code setReturnValue} 的实现（{@code CallbackInfoReturnable.setReturnValue}
 * 首条指令是 {@code invokespecial CallbackInfo.cancel():V}，见 sponge-mixin
 * 0.17.4+mixin.0.8.7 的字节码），先命中者必然把 {@code ci.cancelled} 置真；故本处理体
 * 只需在入口判 {@code cir.isCancelled()} 即「有人已经决定了」，直接 return 让位。
 * 该守卫在「后应用者插在最前」的另一种表述下也是空操作，两种语义下都安全。</p>
 */
@Mixin(value = Mob.class, priority = 1100)
public abstract class W01MobExperienceMixin {
	@Shadow protected int xpReward;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void mite$r196BaseReward(CallbackInfo ci) {
		// Subclass constructors/setSize retain their explicit canonical species reward.
		this.xpReward = 5;
	}

	@Inject(method = "getBaseExperienceReward", at = @At("HEAD"), cancellable = true)
	private void mite$noEquipmentDice(ServerLevel level, CallbackInfoReturnable<Integer> cir) {
		// 同一注入点上另一个 mixin 已 setReturnValue（canonical 物种值）时不覆盖它。
		// 树内同类用法先例：R196WolfTamingMixin.java:68。
		if (cir.isCancelled()) {
			return;
		}
		cir.setReturnValue(this.xpReward);
	}
}

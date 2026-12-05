package com.mite.mixin;

import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村民多余持久化字段抑制（主线 11 P2-3）：{@code ForcedAge}。
 *
 * <p><b>canonical</b>：{@code nk.java}（{@code EntityAgeable}）的 {@code b(by)} 只写 {@code "Age"} 一项，
 * 没有"强制成长值"概念；幼年靠喂食推进成长在 canonical 里也不走独立持久化字段。
 *
 * <p><b>26.3</b>：{@code net/minecraft/world/entity/AgeableMob.java:163-170} 在 {@code canBeABaby()} 为真时
 * 写 {@code "Age"}、{@code "ForcedAge"}、{@code "AgeLocked"} 三个键。前两者对村民是**多余额外字段**
 * （R196 存档里不存在对应语义），本类在 TAIL 移除 {@code "ForcedAge"}，保留 {@code "Age"}（canonical 有）。
 *
 * <p><b>范围</b>：只对 {@link Villager} 生效（{@code (Object) this instanceof Villager}）。{@code AgeLocked}
 * 审计未列、且现代仅由 {@code /data} 或刷怪蛋以外路径写入，故保留不动。
 *
 * <p><b>不改</b>：{@code Age} 的读写与成长速率、{@code ageBoundaryReached}、年龄随机调用顺序。
 */
@Mixin(AgeableMob.class)
public abstract class R196AgeableMobSaveTrimMixin {
	@Inject(method = "addAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("TAIL"))
	private void mite$trimVillagerForcedAge(ValueOutput output, CallbackInfo ci) {
		if ((Object) this instanceof Villager) {
			// canonical nk.b(by) 只有 "Age"；"ForcedAge" 是 26.3 AgeableMob:167 的额外键。
			output.discard("ForcedAge");
		}
	}
}

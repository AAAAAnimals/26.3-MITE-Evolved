package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteAttachments;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 重摔掉落门（{@code of:886-889}）：死亡掉落 {@code dropFewItems} 仅当
 * {@code !has_taken_massive_fall_damage || nextFloat() < 0.1F}。
 *
 * <p>现代对应 {@code dropFewItems} 的为 {@code LivingEntity.dropFromLootTable(ServerLevel,DamageSource,boolean)}
 * （{@code dropAllDeathLoot:1518} 调用）；标记由 {@link com.mite.food.MiteFallDamage} 在掉落伤害
 * ≥ 最大生命一半时置入 {@code MiteAttachments.MASSIVE_FALL_DAMAGE}（{@code of:1094-1097}）。
 *
 * <p><b>登记（差异）</b>：R196 {@code of:892} 装备掉落（{@code a(...)}）与 {@code dropContainedItems:891}
 * **不**受此门限制；端口只门 {@code dropFromLootTable}（近似 {@code dropFewItems}）。
 *
 * <p>Gate the virtual call, not the base implementation: a subclass or its
 * cancellable HEAD injection may replace that implementation entirely.
 */
@Mixin(LivingEntity.class)
public class R196MassiveFallDropMixin {
	@WrapOperation(method = "dropAllDeathLoot", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V"))
	private void mite$r196MassiveFallGate(LivingEntity self, ServerLevel level, DamageSource source,
			boolean playerKilled, Operation<Void> original) {
		boolean denied = Boolean.TRUE.equals(self.getAttached(MiteAttachments.MASSIVE_FALL_DAMAGE))
				&& self.getRandom().nextFloat() >= 0.1F;
		self.setAttached(MiteAttachments.MASSIVE_FALL_LOOT_DENIED, denied);
		if (!denied) {
			original.call(self, level, source, playerKilled);
		}
	}
}

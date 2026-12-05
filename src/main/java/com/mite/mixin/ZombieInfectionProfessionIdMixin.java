package com.mite.mixin;

import com.mite.content.MiteProfessionHolder;

import java.util.OptionalInt;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 原始职业编号在**感染**时的传播（S1-024）。仅本感染回调。
 *
 * <p>在 {@code Zombie.convertVillagerToZombieVillager} 的 {@code convertTo} 回调
 * （{@code lambda$convertVillagerToZombieVillager$0}）中，把**源村民**的可选编号**完整**复制给新僵尸村民：
 * 有值复制原值（含 {@code -1}/MIN/MAX）；未知则清目标（覆盖旧状态）。对应 canonical 感染取源职业编号（{@code tw:260}）。
 * **不**改现代 Holder/交易；**不**从 Holder 反推；**不**强设 0/1/4。保留 S1-015/022 的 {@code setVillagerData} 包装。
 */
@Mixin(Zombie.class)
public abstract class ZombieInfectionProfessionIdMixin {
	@Inject(
			method = "lambda$convertVillagerToZombieVillager$0(Lnet/minecraft/world/entity/npc/villager/Villager;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;)V",
			at = @At("HEAD")
	)
	private void mite$propagateProfessionIdOnInfect(Villager villager, ServerLevel level, ZombieVillager zombieVillager, CallbackInfo ci) {
		MiteProfessionHolder source = (MiteProfessionHolder) villager;
		MiteProfessionHolder target = (MiteProfessionHolder) zombieVillager;
		OptionalInt id = source.mite$getProfessionId();

		if (id.isPresent()) {
			target.mite$setProfessionId(id.getAsInt());
		} else {
			target.mite$clearProfessionId();
		}
	}
}

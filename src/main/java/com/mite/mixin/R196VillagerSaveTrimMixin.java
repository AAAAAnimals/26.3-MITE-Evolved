package com.mite.mixin;

import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村民多余持久化字段抑制（主线 11 P2-3）：{@code Gossips} / {@code LastGossipDecay}。
 *
 * <p><b>canonical</b> {@code ub.java:131-139} 的 {@code b(by)} 只写三项：
 * {@code ub.java:134} {@code "Profession"}、{@code :135} {@code "Riches"}、{@code :137} {@code "Offers"}；
 * 读取侧 {@code ub.java:141-160} 也只认这三项。canonical 的"名声"是**村庄级**
 * （{@code rj}:{@code b(of)}/-1、{@code die} -2、治愈 {@code bz} +5 等），不存在逐村民的 gossip 账本，
 * 也没有 gossip 衰减计时器。
 *
 * <p><b>26.3</b> {@code net/minecraft/world/entity/npc/villager/Villager.java:460-471} 额外写
 * {@code "Gossips"}({@code :465}) 与 {@code "LastGossipDecay"}({@code :468})，并有 24000 刻衰减
 * （{@code Villager.java:836-840}）。这些字段在端口里不驱动任何 R196 语义（R196 名声走
 * {@code MiteVillageRuntime} 的村庄账本），只会把存档写成混入现代语义的形态，故在此移除。
 *
 * <p><b>不改</b>：{@code "VillagerData"}/{@code "VillagerDataFinalized"}（现代投影，交易外观需要）、
 * {@code "Offers"}（canonical 有，另由交易链负责）、NBT 写入的其余顺序。
 */
@Mixin(Villager.class)
public abstract class R196VillagerSaveTrimMixin {
	@Inject(method = "addAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("TAIL"))
	private void mite$trimGossipFields(ValueOutput output, CallbackInfo ci) {
		// canonical ub.b(by):131-139 无 gossip 账本/衰减计时器。
		output.discard("Gossips");
		output.discard("LastGossipDecay");
	}
}

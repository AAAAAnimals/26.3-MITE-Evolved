package com.mite.mixin;

import com.mite.content.MiteProfessionHolder;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ServerLevelAccessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * V1-A（S1-061）：R196 村民**权威职业编号的生成入口**。
 *
 * <p>canonical：
 * <ul>
 *   <li>{@code ub.a(oi):504-507} = {@code this.p(this.q.s.nextInt(5))} —— 初始化（{@code finalizeSpawn}）时用
 *       **世界 RNG** {@code this.q.s} 取 {@code nextInt(5)}，编号 0..4。</li>
 *   <li>{@code ub.b(nk):514-517} —— 繁殖：{@code new ub(this.q)} + {@code var2.a((oi)null)}，同样一次随机。</li>
 * </ul>
 * 编号为独立 int（{@code ub.p/bT:182-188}，DATA 16），**与现代 {@code Holder<VillagerProfession>} 无关**；
 * 工作站/职业等级不得决定或清除它（本 mixin 只补**缺失**时的一次生成，不读现代 Holder）。
 *
 * <p>治愈严格先无条件世界 nextInt(5)，再由传播钩子恢复来源 raw 编号（tw:341-342）。
 */
@Mixin(Villager.class)
public abstract class VillagerProfessionGenesisMixin {
	/** 自然/转换等初始化：缺失时按 canonical {@code ub.a(oi):506} 用世界 RNG 生成 0..4。 */
	@Inject(method = "finalizeSpawn", at = @At("TAIL"))
	private void mite$genesisProfessionOnSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason reason, SpawnGroupData groupData, CallbackInfoReturnable<SpawnGroupData> cir) {
		MiteProfessionHolder self = (MiteProfessionHolder) (Object) this;

		// ub.a(oi):506 is unconditional, including preassigned professions.
		self.mite$setProfessionId(level.getRandom().nextInt(5));
	}

	/** 繁殖：缺失时同样一次世界 RNG 生成（canonical {@code ub.b(nk):514-517}）。 */
	@Inject(method = "getBreedOffspring", at = @At("RETURN"))
	private void mite$genesisProfessionOnBreed(ServerLevel level, AgeableMob partner, CallbackInfoReturnable<Villager> cir) {
		Villager child = cir.getReturnValue();

		if (child != null) {
			MiteProfessionHolder holder = (MiteProfessionHolder) child;

			if (holder.mite$getProfessionId().isEmpty()) {
				holder.mite$setProfessionId(level.getRandom().nextInt(5));
			}
		}
	}
}

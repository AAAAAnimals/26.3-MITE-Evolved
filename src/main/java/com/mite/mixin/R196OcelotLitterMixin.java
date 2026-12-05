package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.ServerLevelAccessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MOB-AUDIT（2026-10-29，动物链 P1-8）：豹猫生成时 1/7 概率额外带两只幼崽。
 *
 * <pre>
 * canonical rx.java:250-263（finalizeSpawn 末尾）
 *   if (this.q.s.nextInt(7) == 0) {
 *      for (int var2 = 0; var2 &lt; 2; var2++) {
 *         rx var3 = new rx(this.q);
 *         var3.b(this.u, this.v, this.w, this.A, 0.0F);
 *         var3.setGrowingAgeToNewborn();
 *         this.q.d(var3);
 *      }
 *   }
 * </pre>
 *
 * <p>要点：①不管抽没抽中，{@code nextInt(7)} 都必消耗一次随机数；②幼崽出生点为母体坐标 + 母体 yaw；
 * ③{@code setGrowingAgeToNewborn()} ≈ 现代 {@code setBaby(true)}。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Ocelot.class)
public abstract class R196OcelotLitterMixin {

	@Inject(method = "finalizeSpawn", at = @At("RETURN"))
	private void mite$r196OcelotLitter(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason spawnReason, @SuppressWarnings("rawtypes") SpawnGroupData groupData,
			CallbackInfoReturnable<SpawnGroupData> cir) {
		Ocelot self = (Ocelot) (Object) this;
		ServerLevel serverLevel = level.getLevel();

		if (serverLevel.getRandom().nextInt(7) != 0) {
			return;
		}

		for (int i = 0; i < 2; i++) {
			Ocelot kit = EntityTypes.OCELOT.create(serverLevel, EntitySpawnReason.MOB_SUMMONED);

			if (kit == null) {
				continue;
			}

			kit.snapTo(self.getX(), self.getY(), self.getZ(), self.getYRot(), 0.0F);
			kit.setBaby(true);
			serverLevel.addFreshEntity(kit);
		}
	}
}

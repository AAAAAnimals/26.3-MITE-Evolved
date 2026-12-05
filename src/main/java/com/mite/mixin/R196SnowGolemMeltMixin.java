package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteDamageSources;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 雪人融化（{@code sb.c():30-55}）：
 *
 * <pre>
 * int t = getTicksExistedWithOffset();                       // nn:308-310 = tickCount + id*47
 * if (t % (H() ? 40 : 100) == 0 &amp;&amp; G())                      // 在水里→40，否则 100；仅“湿”时生效
 *    attackEntityFrom(melt, 1.0F);
 * else {
 *    float temp = world.a(x, z).j();                          // 群系基础温度
 *    if (temp &gt;= 0.2F) {
 *       int rate = &lt;=0.4:4000 / &lt;=0.6:3000 / &lt;=0.8:2000 / &lt;=1.0:1000 / &lt;=1.2:500 / &lt;=1.4:300 / &lt;=1.6:200 / else 100;
 *       if (t % rate == 0) attackEntityFrom(melt, 1.0F);
 *    }
 * }
 * </pre>
 *
 * <p>现代 {@code SnowGolem.aiStep:91-96} 读 {@code SNOW_GOLEM_MELTS} 环境属性，命中即**每 tick**
 * {@code onFire} 1 点。此处把该属性读数改为 {@code false}（彻底关闭现代逐刻融化），再按 R196 表逐刻自算。
 *
 * <p><b>调用点实参类型</b>（2026-10-25 实测崩溃后以 {@code javap -c} 实证）：{@code SnowGolem.aiStep}
 * 第 32 字节是 {@code invokevirtual
 * Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;getValue(...)}——接收者是
 * {@code serverLevel.environmentAttributes()} 的**类**类型 {@code EnvironmentAttributeSystem}
 * （{@code ServerLevel.java:347-349}），不是接口 {@code EnvironmentAttributeReader}；写成接口时
 * 扫描 0 处、启动即 {@code Critical injection failure}。
 */
@Mixin(SnowGolem.class)
public abstract class R196SnowGolemMeltMixin {
	@ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;getValue"
					+ "(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/world/phys/Vec3;)Ljava/lang/Object;"))
	private Object mite$disableVanillaMelt(Object original) {
		return Boolean.FALSE;
	}

	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "isSensitiveToWater", at = @At("RETURN"))
	private boolean mite$noModernWaterDamage(boolean original) {
		return false;
	}

	@Inject(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/golem/AbstractGolem;aiStep()V", shift = At.Shift.AFTER), cancellable = true)
	private void mite$r196AiStep(CallbackInfo ci) {
		SnowGolem self = (SnowGolem) (Object) this;
		mite$r196Melt();
		// sb.c:57-64: no mobGriefing gate, temperature strictly below 0.8.
		for (int i = 0; i < 4; i++) {
			int x = net.minecraft.util.Mth.floor(self.getX() + (i % 2 * 2 - 1) * 0.25F);
			int y = net.minecraft.util.Mth.floor(self.getY());
			int z = net.minecraft.util.Mth.floor(self.getZ() + (i / 2 % 2 * 2 - 1) * 0.25F);
			var pos = new net.minecraft.core.BlockPos(x, y, z);
			var snow = net.minecraft.world.level.block.Blocks.SNOW.defaultBlockState();
			// canonical sb.java:61 `aqz.aX.canOccurAt(world, x, y, z, 0)`：
			//   aX = arf(78)（aqz.java:118）；canOccurAt（aqz.java:1529-1531）= world.c(x,y,z)（空，abw.java:951-953）
			//   && canBePlacedAt -> isLegalAt -> isLegalOn(metadata=0, below)
			//   而 arf.java:49-53：depth(0)=1 != maxDepth(8) ⇒ 要求 below.isTopFlatAndSolid(belowMetadata)
			//   （isTopFlatAndSolid = aqz.java:1493 -> isFaceFlatAndSolid(metadata, TOP)，见 MiteR196BlockFaces）。
			// 现代 SnowLayerBlock.canSurvive 用 SUPPORT_OVERRIDE/CANNOT_SUPPORT 标签 + isFaceFull(UP) + 同类 LAYERS==8
			//   （SnowLayerBlock.java:71-79），对「下方是下半台阶/下半活板门」等 canonical 视为 TOP 平整的情况会误判，
			//   故在此改用 canonical 表，不再调 canSurvive。
			if (self.level().getBlockState(pos).isAir()
					&& self.level().getBiome(pos).value().getBaseTemperature() < 0.8F
					&& com.mite.content.MiteR196BlockFaces.isTopFlatAndSolid(self.level().getBlockState(pos.below()))) {
				// canonical `world.c(x,y,z,blockId)` = f(x,y,z,id,0,3)（abw.java:1265-1267）⇒ metadata 0 / flags 3。
				self.level().setBlock(pos, snow, 3);
			}
		}
		ci.cancel();
	}

	@org.spongepowered.asm.mixin.Unique
	private void mite$r196Melt() {
		SnowGolem self = (SnowGolem) (Object) this;

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		int ticks = self.tickCount + self.getId() * 47; // canonical nn:308-310
		var pos = self.blockPosition();
		boolean inWater = com.mite.content.MiteWetTicks.isInWaterMaterial(self);
		boolean wet = com.mite.content.MiteWetTicks.isWet(self);

		if (ticks % (inWater ? 40 : 100) == 0 && wet) {
			self.hurtServer(level, MiteDamageSources.melt(level), 1.0F);
			return;
		}

		Biome biome = level.getBiome(pos).value();
		float temperature = biome.getBaseTemperature();

		if (temperature < 0.2F) {
			return;
		}

		int rate;

		if (temperature <= 0.4F) {
			rate = 4000;
		} else if (temperature <= 0.6F) {
			rate = 3000;
		} else if (temperature <= 0.8F) {
			rate = 2000;
		} else if (temperature <= 1.0F) {
			rate = 1000;
		} else if (temperature <= 1.2F) {
			rate = 500;
		} else if (temperature <= 1.4F) {
			rate = 300;
		} else if (temperature <= 1.6F) {
			rate = 200;
		} else {
			rate = 100;
		}

		if (ticks % rate == 0) {
			self.hurtServer(level, MiteDamageSources.melt(level), 1.0F);
		}
	}
}
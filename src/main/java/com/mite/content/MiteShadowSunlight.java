package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/**
 * R196 暗影系生物的「阳光伤害 / 黑暗中回血」。
 *
 * <pre>
 * EntityShadow.c():44-53 / EntityNightwing.c():33-43（服务端）
 *   if (isInSunlight()) attackEntityFrom(new Damage(nb.sunlight, 1000.0F));
 *   else if (this.ac % 40 == 0) {
 *       float brightness = this.d(1.0F);                 // nn.d(float):1488 = world.q(x, y, z) 位置亮度
 *       int amount_to_heal = (int)((0.4F - brightness) * 10.0F);
 *       if (amount_to_heal > 0) this.f(amount_to_heal);
 *   }
 * // abw.isInSunlight:5784 = world.v()（白天） && world.l(x,y,z)（可见天空） && !world.isPrecipitating(true)
 * </pre>
 *
 * <p>独立 sunlight 类型保留 nb 默认属性；亮度表按 aei/aej 浮点公式。
 * 位置亮度全程走 W07R196Light：{@code abw.b:1370-1415} 的邻面采样顺序（含
 * {@code MiteBlockProperties.useNeighborBrightness} 与 UP/DOWN/SOUTH/NORTH/EAST/WEST 次序）、
 * {@code nn.d:1478-1490} 的干燥群系忽略天气一次性标志（{@code acq.G == 0 && !血月}）以及
 * {@code abw.n:1366-1367} 的天空/方块取最大。R196 的每区块 byte[] 存储与待更新队列
 * （{@code adr:13,29-30,41-52}）在宿主没有对应物，见 F-0057 的平台差异记录。
 */
public final class MiteShadowSunlight {
	private MiteShadowSunlight() {
	}

	public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> SUNLIGHT =
			net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
					net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "sunlight"));

	/** R196 每 tick 调用（{@code c()} 内）。 */
	public static void tick(Mob mob) {
		if (!(mob.level() instanceof ServerLevel level) || mob.getHealth() <= 0.0F) {
			return;
		}

		if (isInSunlight(level, mob.blockPosition())) {
			mob.hurtServer(level, new net.minecraft.world.damagesource.DamageSource(
					level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
							.getOrThrow(SUNLIGHT)), 1000.0F);
		} else if (mob.tickCount % 40 == 0) {
			float brightness = W07R196Light.entityBrightness(mob);
			int amountToHeal = (int) ((0.4F - brightness) * 10.0F);

			if (amountToHeal > 0) {
				mob.heal((float) amountToHeal);
			}
		}
	}

	/** aei.a:57-69 and aej.a:17-23: preserve all float evaluation and intermediate drop-off. */
	public static float brightness(net.minecraft.world.level.Level level, int light) {
		return W07R196Light.brightness(level, light);
	}

	/** R196 {@code abw.isInSunlight:5784}。 */
	public static boolean isInSunlight(ServerLevel level, BlockPos pos) {
		return MiteMoon.isDaytime(level.getOverworldClockTime()) && MiteOutdoors.columnSeesSky(level, pos)
				&& !(level.getRainLevel(1.0F) > 0.2F);
	}
}

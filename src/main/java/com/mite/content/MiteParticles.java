package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * MITE 专用粒子类型（canonical {@code bfl:2425-2428}：{@code EnumParticle.manure} → {@code beq}，纹理 98，颜色 0.4/0.3/0.2）。
 *
 * <p>替代 r75/r76 的 {@code ENTITY_EFFECT}+颜色近似，使 manure FX 走真实专用粒子路径。
 * {@code SimpleParticleType} 构造函数为 {@code protected}，故以内部子类实例化。
 *
 * <p><b>未完成</b>：客户端工厂/资源（{@code assets/mite/particles/manure.json} + 精灵）与 {@code beq:4-31}/{@code beg}
 * 的构造运动、大小、寿命、每 tick {@code *0.99} 衰减、年龄判断（含 {@code RNG.float_1} 表）待接入；本步仅注册类型。
 */
public final class MiteParticles {
	private MiteParticles() {
	}

	/** canonical {@code bfl:2425-2428}：manure 粒子类型。 */
	public static final SimpleParticleType MANURE = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath("mite", "manure"),
			new ManureType());

	/** canonical {@code bfl:2370-2371}：{@code EnumParticle.runegate} → {@code bej(type=1)}（蓝染）。 */
	public static final SimpleParticleType RUNEGATE = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath("mite", "runegate"),
			new ManureType());

	private static final class ManureType extends SimpleParticleType {
		ManureType() {
			super(false);
		}
	}

	/** canonical {@code bfl:2366-2367}：{@code EnumParticle.portal_underworld} → {@code bej(type=0)}（末影珍珠 32×）。 */
	public static final SimpleParticleType UNDERWORLD_PORTAL = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath("mite", "underworld_portal"),
			new ManureType());

	/** canonical {@code bfl:2368-2369}：{@code EnumParticle.portal_nether} → {@code bej(type=2)}。 */
	public static final SimpleParticleType NETHER_PORTAL = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath("mite", "nether_portal"),
			new ManureType());

	/**
	 * canonical {@code bfl:2433-2434}：{@code EnumParticle.sacred} → {@code new EntitySacredFX(world,x,y,z)}
	 * （唯一生产点 {@code ant.java:117-129} = 枯萎木方块的随机显示 tick；纹理 = 粒子图集索引 {@code 100}）。
	 */
	public static final SimpleParticleType SACRED = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath("mite", "sacred"),
			new ManureType());

	public static void register() {
		// 触发类加载与注册。
	}
}

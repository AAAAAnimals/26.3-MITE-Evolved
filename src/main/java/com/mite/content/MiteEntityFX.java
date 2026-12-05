package com.mite.content;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * canonical {@code bcw.handleEntityFX} 的实体 FX 集中适配点（工单 #40 / 09 共用）。
 *
 * <p>本类只放**被多处消费**的 FX；单点消费仍留在各自类内。
 */
public final class MiteEntityFX {
	private MiteEntityFX() {
	}

	/**
	 * canonical {@code nn.causeQuenchEffect():1231-1233} → {@code EnumEntityFX.steam_with_hiss}
	 * （{@code bcw:1779-1781}）：
	 * <pre>
	 * entity.spawnSteamParticles(entity.ae ? 10 : 5);        // nn:718-720 → spawnParticles(explode, n, 0.02F)
	 * world.a(posX, foot_pos_y + entity.P / 2.0F, posZ, "random.fizz", 0.7F,
	 *         1.6F + (this.e.nextFloat() - this.e.nextFloat()) * 0.4F, false);
	 * </pre>
	 * {@code entity.ae} = 该实体**在水中**（{@code nn.I():1388-1405}）⇒ 端口 {@code isInWater()}；
	 * 音高用**世界随机 2 次**（{@code bcw.e} = 世界随机）。
	 *
	 * <p><b>F-0993（2026-10-27 闭环）</b>：canonical 该 FX 由**客户端** {@code bcw.handleEntityFX:1779-1781}
	 * 解释，逐颗高斯/位置与 {@code fizz} 音高随机都在客户端抽取；服务端只发分支信号（{@code nn.entityFX:753-762}）。
	 * 故此处改为投递 {@link MiteR196EntityFxPayload}（kind = {@link MiteR196EntityFxClientFX#STEAM_WITH_HISS}），
	 * 不再在服务端 {@code sendParticles}/{@code playSound}（原实现多消耗 2 次世界随机，且粒子侧别与生命周期不符）。
	 */
	public static void steamWithHiss(ServerLevel level, Entity victim) {
		MiteR196EntityFxPayload.send(level, victim, MiteR196EntityFxClientFX.STEAM_WITH_HISS);
	}

	/**
	 * canonical {@code nn.spawnSingleSteamParticle(true):1235-1241} → {@code EnumEntityFX.single_steam_particle_with_hiss}
	 * （{@code bcw:1782-1784}）：
	 * <pre>
	 * entity.spawnSteamParticles(1);                          // nn:718-720 → spawnParticles(explode, 1, 0.02F)
	 * world.a(posX, center_pos_y, posZ, "random.fizz", 0.4F,
	 *         1.6F + (this.e.nextFloat() - this.e.nextFloat()) * 0.4F, false);
	 * </pre>
	 * 与 {@link #steamWithHiss} 同位置约定（粒子在实体顶、音在实体中部）；音量 0.4、音高由客户端包处理随机抽取 2 次
	 * （{@code bcw.e} = 包处理随机）。**逐值不同点**：粒子数固定 <b>1</b>、音量 <b>0.4F</b>（非 0.7F）。
	 *
	 * <p>{@code uh:270-273}（燃烧中的箭在雨中每 {@code nextInt(17)+3} tick）为该 FX 的消费点。
	 */
	public static void singleSteamParticleWithHiss(ServerLevel level, Entity victim) {
		MiteR196EntityFxPayload.send(level, victim, MiteR196EntityFxClientFX.SINGLE_STEAM_PARTICLE_WITH_HISS);
	}

	/**
	 * canonical {@code EnumEntityFX.summoned}（{@code bcw:1785-1786}）：{@code entity.spawnSteamParticles(10)} ——
	 * <b>无音效</b>（与 {@link #steamWithHiss} 的唯一差别：粒子数固定 10、不播 {@code random.fizz}）。
	 *
	 * <p>消费点：{@code EntityBoneLord:208}（骨王召唤兵）与 {@code tv:191}（女巫召唤狼）。
	 * 位置约定同 {@link #steamWithHiss}（粒子在实体顶；{@code nn.spawnSteamParticles} 为实体方法）。
	 * 现走 {@link MiteR196EntityFxPayload}（kind = {@link MiteR196EntityFxClientFX#SUMMONED}），由客户端解释器按
	 * {@code spawnParticles(explode, 10, 0.02F)} 逐颗抽取。
	 */
	public static void summoned(ServerLevel level, Entity entity) {
		MiteR196EntityFxPayload.send(level, entity, MiteR196EntityFxClientFX.SUMMONED);
	}

	/**
	 * canonical {@code EnumEntityFX.heal}（{@code bcw:1832-1833}）：{@code entity.spawnParticle(EnumParticle.heart, 0.0F)}
	 * —— **1 颗心形粒子、无音效**。
	 *
	 * <p>消费点：{@code rs:753-760}（**马**接受喂食且 temper 未满 ⇒ {@code entityFX(heal)} ⇒ 紧接 {@code t(temper_modifier)}）；
	 * 现代等价链 = {@code AbstractHorse} 喂食门（`AbstractHorse.java:483`：`temper > 0 && (itemUsed || !isTamed()) &&
	 * getTemper() < getMaxTemper() && !isClientSide()`）⇒ {@code modifyTemper(temper)}（`:250`）⇒ 端口挂
	 * {@code R196HorseHealFxMixin}。
	 *
	 * <p><b>登记（位置约定）</b>：R196 {@code spawnParticle(kind, 0.0F)} 的随机位置在实体包围盒内；端口沿用**现代
	 * {@code AbstractHorse} 同方法内的既有约定**（`getRandomX(1.0)/getRandomY()+0.5/getRandomZ(1.0)`，见 `:475`
	 * 的 {@code HAPPY_VILLAGER} 行），以保证同源一致性。
	 */
	/**
	 * canonical {@code EnumEntityFX.smoke}（{@code bcw:1790-1791}）：{@code entity.spawnLargeSmokeParticles(10)}
	 * —— **无音效**。
	 * <pre>
	 * nn.spawnLargeSmokeParticles(num_particles):726-728 → spawnParticles(EnumParticle.largesmoke, n, 0.02F)
	 * </pre>
	 *
	 * <p>消费点：{@code EntityEarthElemental.convertToMagma():170-181}（`:174` 黏土分支 / `:178` 非黏土分支，
	 * 判据 = **类型位真正变化**）。
	 * 位置约定同 {@link #steamWithHiss}（粒子在实体顶）。
	 * 现走 {@link MiteR196EntityFxPayload}（kind = {@link MiteR196EntityFxClientFX#SMOKE}），由客户端解释器按
	 * {@code spawnParticles(largesmoke, 10, 0.02F)} 逐颗抽取（含 2.5F 尺寸因子，见 {@code bel} 构造参数）。
	 */
	public static void smoke(ServerLevel level, Entity entity) {
		MiteR196EntityFxPayload.send(level, entity, MiteR196EntityFxClientFX.SMOKE);
	}

	public static void heal(ServerLevel level, Entity entity) {
		level.sendParticles(ParticleTypes.HEART, entity.getRandomX(1.0), entity.getRandomY() + 0.5,
				entity.getRandomZ(1.0), 1, 0.0, 0.0, 0.0, 0.0);
	}

	/**
	 * canonical {@code EnumEntityFX.vampiric_gain}（{@code bcw:1834-1836}）：`entity.spawnParticle(EnumParticle.vampiric_gain, 0.0F)`
	 * ；{@code bfl:2414-2416} 该粒子与 heart **同一 {@code beb}（EntityHeartFX）类**，仅多 `i(8)`（图标序号 8）。
	 * 消费点：{@code uf:1232}（玩家近战吸血）、{@code tm:95/161}、{@code EntityVampireBat:66}、{@code uv:35}。
	 *
	 * <p><b>登记（近似）</b>：现代 {@code ParticleTypes.HEART} 无「图标序号」参数，R196 的 icon 8 无对应；沿用 HEART
	 * 单颗粒（与 {@link #heal} 同位置约定），视觉差异待游戏目视裁定。
	 */
	public static void vampiricGain(ServerLevel level, Entity entity) {
		level.sendParticles(ParticleTypes.HEART, entity.getRandomX(1.0), entity.getRandomY() + 0.5,
				entity.getRandomZ(1.0), 1, 0.0, 0.0, 0.0, 0.0);
	}
}

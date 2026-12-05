package com.mite.content;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;

/**
 * canonical {@code nn.spawnFragParticles():2715-2758}（{@code EnumEntityFX.frags} 的客户端消费点
 * {@code bcw:1798-1799}）的现代等价链。
 *
 * <p>R196 的调用链是：{@code tf:113}（普通苦力怕）/ {@code EntityInfernalCreeper:34-37} 提供物品 id、
 * {@code tc:71}（下界刷怪蛋实体）+ {@code EntityNetherspawn:44} 同理 →
 * 服务端 {@code nn.entityFX(EnumEntityFX.frags):753-764} 发 {@code Packet85SimpleSignal} →
 * 客户端 {@code bcw:1798-1799} 调 {@code entity.spawnFragParticles()}。粒子本体是
 * {@code EnumParticle.iconcrack} + 物品 id（{@code nn:2743-2754}）。
 *
 * <p>现代等价：服务端直接把每个粒子写成 {@code ParticleTypes.ITEM}（{@code ItemParticleOption}）的
 * 粒子包，由**原版客户端**渲染，因此 R196 的自定义包 + 客户端消费者两段在端口里**不需要**复刻
 * （服务端广播即等价物；见回执登记的差异项）。
 *
 * <p><b>逐值忠实</b>（数值/顺序/随机调用全部照搬）：
 * <pre>
 * frag_particles = getNumFragParticles();                    // nn:2711-2713，全工程唯一值 40（无子类覆盖）
 * for i in 0..&lt;frag_particles:
 *    vel_x = nextFloat()*0.2F - 0.1F;                        // nn:2728
 *    vel_y = nextFloat()*0.2F - 0.1F;                        // nn:2729
 *    vel_z = nextFloat()*0.2F - 0.1F;                        // nn:2732 初始化后判断
 *    while (vel_x²+vel_y²+vel_z² &lt; 0.25F) { 三个分量各 *= 2.0F; }   // nn:2732-2735
 *    while (vel_x²+vel_y²+vel_z² &lt; 1.0F)  { 三个分量各 *= 1.1F; }   // nn:2737-2741
 *    spawnParticleEx(iconcrack, frag_item_id, 0,
 *        this.u + nextFloat()*this.O - this.O/2.0F,          // nn:2748
 *        this.v + nextFloat()*this.P,                        // nn:2749
 *        this.w + nextFloat()*this.O - this.O/2.0F,          // nn:2750
 *        vel_x, vel_y, vel_z);                               // nn:2751-2753
 * </pre>
 * 每颗粒子**恰好 6 次实体随机**（3 次速度 + 3 次位置），顺序不变；两个 while 循环内**不抽随机**。
 *
 * <p><b>登记（近似，待游戏目视裁定）</b>：
 * <ol>
 *   <li>R196 {@code iconcrack} 用物品**图标贴图**渲染（{@code beb} 裂纹贴图族）；现代 {@code ParticleTypes.ITEM}
 *       渲染的是**物品模型**（本端口给 {@code frag/*} 贴图配 {@code item/generated} 平面模型，视觉最接近）；
 *       粒子尺寸/寿命/重力曲线由原版客户端决定，数值未逐项对照；</li>
 *   <li>R196 用**一个**包让客户端循环生成 40 颗；端口逐颗发包（40 个 {@code ClientboundLevelParticlesPacket}），
 *       只因每颗的速度/位置都是服务端实体随机算出的定值。视觉等价、网络包数不同；</li>
 *   <li>R196 消费者在客户端读 {@code entity.P}/{@code O}（服务端已算好位置，客户端只补齐包围盒随机）；
 *       端口在服务端一次算完，随机源仍是**实体随机**（{@code nn.ab}），与 R196 相同。</li>
 * </ol>
 */
public final class MiteFragParticles {
	/** canonical {@code nn.getNumFragParticles():2711-2713}：R196 全工程唯一值，无子类覆盖。 */
	public static final int NUM_FRAG_PARTICLES = 40;

	/**
	 * 广播一次 {@code EnumEntityFX.frags}。
	 *
	 * @param level    服务端世界（{@code nn:2715-2718} 只允许在 server 侧执行）
	 * @param entity   拥有该 FX 的实体（{@code tf} 苦力怕 / {@code EntityInfernalCreeper} / 下界刷怪蛋实体）
	 * @param fragItem R196 {@code getFragParticle()} 指向的碎片物品；{@code null} 等价于 R196
	 *                 {@code frag_item_id < 0}（{@code nn:2720-2723} 直接返回 false）
	 * @return 是否实际生成（对应 {@code nn:2757 return frag_particles > 0}）
	 */
	public static boolean frags(ServerLevel level, Entity entity, Item fragItem) {
		if (fragItem == null) {
			return false;
		}

		RandomSource random = entity.getRandom();   // nn.ab = 实体随机
		ItemParticleOption particle = new ItemParticleOption(ParticleTypes.ITEM, fragItem);
		double posX = entity.getX();                // nn.u
		double posY = entity.getY();                // nn.v（脚部）
		double posZ = entity.getZ();                // nn.w
		float width = entity.getBbWidth();          // nn.O
		float height = entity.getBbHeight();        // nn.P

		for (int i = 0; i < NUM_FRAG_PARTICLES; i++) {
			float velX = random.nextFloat() * 0.2F - 0.1F;
			float velY = random.nextFloat() * 0.2F - 0.1F;
			float velZ = random.nextFloat() * 0.2F - 0.1F;

			// nn:2732-2735：模长 < 0.25 则三分量同时 ×2（条件先判后做，与 for 的更新式等价）
			while (velX * velX + velY * velY + velZ * velZ < 0.25F) {
				velX *= 2.0F;
				velY *= 2.0F;
				velZ *= 2.0F;
			}

			// nn:2737-2741：模长 < 1.0 则三分量同时 ×1.1
			while (velX * velX + velY * velY + velZ * velZ < 1.0F) {
				velX *= 1.1F;
				velY *= 1.1F;
				velZ *= 1.1F;
			}

			double spawnX = posX + random.nextFloat() * width - width / 2.0F;
			double spawnY = posY + random.nextFloat() * height;
			double spawnZ = posZ + random.nextFloat() * width - width / 2.0F;

			// count = 0 ⇒ 客户端按 xDist/yDist/zDist × speed 当作**单颗**粒子的初速
			// （ClientPacketListener.handleParticleEvent:2230-2234），故 speed 取 1.0 保持 vel_* 原值。
			level.sendParticles(particle, spawnX, spawnY, spawnZ, 0, velX, velY, velZ, 1.0);
		}

		return NUM_FRAG_PARTICLES > 0;
	}

	private MiteFragParticles() {
	}
}

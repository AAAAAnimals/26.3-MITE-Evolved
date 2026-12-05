package com.mite.content;

import net.minecraft.world.entity.Entity;

/**
 * O-298（FS-AI-GRP-01）：R196 的 {@code last_harming_entity} 专用载体。
 *
 * <pre>
 * canonical：of/nn.getLastHarmingEntity()/setLastHarmingEntity(nn)
 *   写入点：og.warnPeersOfAttacker:1340-1349（示警成功才保留、失败回滚置 null）
 *   读点：  EntityLivestock.considerFleeing:344-349 / considerStopFleeing:351-364
 *           EntityAIFleeAttackerOrPanic:12（逃跑路径按 attacker 的 u/v/w 计算）
 * </pre>
 *
 * <p><b>为什么域是 {@code Entity} 而不是 {@code LivingEntity}</b>：canonical 的类型是 {@code nn}（Entity），
 * 写入点的来源是 {@code rp.java:146-168} 的 {@code damage.getResponsibleEntity()}，而
 * {@code nc.java:51-54 getResponsibleEntity()} 可以返回**非生物**（TNT 爆炸源、owner 为非生物的伤害）；
 * {@code EntityAIFleeAttackerOrPanic.java:11-13,42-48} 也只把 attacker 当坐标载体用。端口早期用
 * {@code LivingEntity} 收窄，会在「非生物攻击」时整条同伴示警丢失（F-0954 / F-0401 的 DIFF）。
 *
 * <p>持久化语义见 {@code of.java:399-401} 与 {@code :441-448}（按 unique-id 字符串存读），由
 * {@code mixin/R196LastHarmingMixin} 负责。
 *
 * <p>本接口只承载「谁上次伤害了我」这一事实，与 {@code getLastHurtByMob()}（现代伤害系统写入、含义不同）解耦。
 */
public interface MiteLastHarming {
	/** canonical {@code of.getLastHarmingEntity():2470-2476}；无则 {@code null}。 */
	Entity mite$getLastHarmingEntity();

	/** canonical {@code of.setLastHarmingEntity(nn):2470-2476}；{@code null} 表示清除。 */
	void mite$setLastHarmingEntity(Entity entity);
}

package com.mite.content;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * R196 出生加成（spawn bonus）唯一入口。
 *
 * <p>canonical：{@code reference/MITE-R196-verified-src/og.java:1116-1119} ——
 *
 * <pre>
 * if (!this.bV().b(ATTACK_DAMAGE_MODIFIER_ID)) { ... }   // 略，见下
 * this.bV()...                                           // 见 og:1116-1119 原文
 * </pre>
 *
 * 实际语义（逐行核对 {@code og.java:1116-1119}）：
 *
 * <pre>
 * AttributeInstance var1 = this.bV();                       // FOLLOW_RANGE
 * var1.b(new AttributeModifier(og.q, this.Z().nextGaussian() * 0.05D,
 *         AttributeModifier.c));                            // ADD_MULTIPLIED_BASE
 * </pre>
 *
 * 即：<b>一次实体 RNG</b>{@code nextGaussian()*0.05} 写入 FOLLOW_RANGE 的
 * {@code ADD_MULTIPLIED_BASE} 永久修饰符；<b>没有</b> {@code hasModifier} 门、
 * <b>没有</b>任何额外抽取、也没有左手（left-handed）抽签。
 *
 * <p>26.3 宿主 {@code reference/mc-26.3-src/net/minecraft/world/entity/Mob.java:1078-1091}
 * 的 {@code finalizeSpawn} 与 canonical 差四处：
 * <ol>
 *   <li>{@code :1081} 用<b>世界</b> RNG（{@code level.getRandom()}），canonical 用<b>实体</b> RNG
 *       （{@code this.Z()}＝{@code mob.getRandom()}）；</li>
 *   <li>{@code :1085} 是 {@code triangle(0.0, 0.11485)}（两类随机、两次抽取），canonical 是一次
 *       {@code nextGaussian()}；</li>
 *   <li>{@code :1083} 的 {@code hasModifier} 门与 canonical 的「无条件重写」不同；</li>
 *   <li>{@code :1089} {@code setLeftHanded(random.nextFloat() &lt; 0.05F)} 多抽一次世界随机，
 *       canonical 无此抽签。</li>
 * </ol>
 *
 * <p>抵消方式（由 {@code R196SpawnBonusMixin} 落地）：在 {@code finalizeSpawn} HEAD 先调用本类
 * {@link #applyR196(Mob)}，用<b>同 id</b>修饰符把 canonical 值写进去 ⇒ 宿主 {@code :1083} 的
 * {@code hasModifier} 判真而跳过 {@code triangle}（世界随机零消耗）；再 {@code @Redirect}
 * 宿主 {@code :1089} 的 {@code nextFloat()} 常量返回 1.0F 且不调用原方法 ⇒ {@code setLeftHanded(false)}
 * 且零抽取，与 canonical「无左手抽签」一致。
 *
 * <p>同一 id 的字符串必须与宿主一致（{@code minecraft:random_spawn_bonus}，
 * 见 {@code Mob.java:122}）；修饰符按 id 比较，因此本类无需 {@code @Shadow} 宿主的 protected 常量。
 */
public final class MiteSpawnBonus {
	/** 与宿主 {@code Mob.RANDOM_SPAWN_BONUS_ID}（{@code Mob.java:122}）同值。 */
	public static final Identifier R196_RANDOM_SPAWN_BONUS_ID = Identifier.withDefaultNamespace("random_spawn_bonus");

	private MiteSpawnBonus() {
	}

	/**
	 * 按 canonical {@code og.java:1116-1119} 给 FOLLOW_RANGE 写入出生加成。
	 *
	 * <p>抽取顺序：<b>恰好一次</b> {@code mob.getRandom().nextGaussian()}（实体 RNG）。
	 * 若该修饰符已存在（例如读档后重跑 {@code finalizeSpawn}），仍然按 canonical 无条件重写，
	 * 不额外抽随机 —— 与 canonical「赋值而非累加」一致。
	 */
	public static void applyR196(Mob mob) {
		AttributeInstance followRange = mob.getAttribute(Attributes.FOLLOW_RANGE);
		if (followRange == null) {
			return;
		}
		followRange.removeModifier(R196_RANDOM_SPAWN_BONUS_ID);
		double bonus = mob.getRandom().nextGaussian() * 0.05D;
		followRange.addPermanentModifier(new AttributeModifier(
				R196_RANDOM_SPAWN_BONUS_ID, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
	}

	/** 供诊断/单测使用：当前 FOLLOW_RANGE 上是否有本机制的修饰符。 */
	public static boolean hasSpawnBonus(Mob mob) {
		AttributeInstance followRange = mob.getAttribute(Attributes.FOLLOW_RANGE);
		return followRange != null && followRange.hasModifier(R196_RANDOM_SPAWN_BONUS_ID);
	}
}

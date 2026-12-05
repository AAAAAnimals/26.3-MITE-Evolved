package com.mite.content;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;

/**
 * R196 实体身份判定（**单一真源**）——供多处复用，避免各处以现代基类近似导致**过度授予**。
 *
 * <p><b>{@code tr}</b>（R196 骷髅族）：canonical {@code nt.java:177 a(tr.class, "Skeleton", 51)}；
 * 显式 {@code extends tr} 者仅 {@code EntityLongdead}（{@code EntityLongdead.java:1}）与
 * {@code EntityBoneLord}（{@code EntityBoneLord.java:4}）。
 * 端口 MITE 骷髅族 {@code MiteLongdead extends Skeleton} / {@code MiteLongdeadGuardian extends MiteLongdead} /
 * {@code MiteSkeletonLord extends Skeleton} / {@code MiteAncientSkeletonLord extends MiteSkeletonLord}
 * ⇒ **{@code instanceof Skeleton} 即 R196 {@code tr} 族**。
 *
 * <p>⚠ **不得**用 {@code AbstractSkeleton} 代替：其现代独有分支（wither_skeleton / stray / bogged）在 R196
 * **无对应** ⇒ 若用它，会给这些实体凭空授予 R196 骷髅行为（红线 1）。同理 {@code MiteAchievementGrant.isR196ThMonster}
 * 是 **{@code th}** 族（更宽：含僵尸/苦力怕/蜘蛛/软泥…）⇒ 不可当作 {@code tr}。
 *
 * <p><b>与 {@code isR196ThMonster} 的关系（2026-10-16 roll14，GM §2 建议）</b>：二者**不可合并/delegate** ——
 * {@code th.java:1 interface th extends nl}，其实现者为 {@code EntityCubic}/{@code EntityHellhound}/{@code sk}/{@code tj}/
 * {@code tm}（{@code tm}=Monster 基类 ⇒ 覆盖**全部怪物**）；{@code tr}（{@code Skeleton}）只是其一子集 ⇒ **{@code th} ⊋ {@code tr}**。
 */
public final class MiteEntityIdentity {
	private MiteEntityIdentity() {
	}

	/** canonical R196 {@code tr}（{@code nt:177}）：vanilla {@code Skeleton} + 其子类（含 MITE 长亡/骨王族）。 */
	public static boolean isR196Tr(Entity entity) {
		return entity instanceof Skeleton;
	}

	/**
	 * canonical R196 {@code of.aM():589-591} / {@code aY()==oj.b}（亡灵集合）：
	 * <ul>
	 *   <li>{@code tr}（Skeleton 族，含 Longdead/LongdeadGuardian/BoneLord/AncientBoneLord）、
	 *       {@code tw}（Zombie 族，含 Revenant）、{@code sm}（Wither）；</li>
	 *   <li>显式 {@code aY()=oj.b}：{@code EntityNightwing:79-82}、{@code EntityShadow:102-105}、
	 *       {@code EntityWight}、{@code EntityRevenant:4 extends tw}（已含）。</li>
	 * </ul>
	 * <b>不含</b> {@code EntityGhoul}（{@code EntityGhoul.java:78-81} 显式 {@code oj.a}）、
	 * 也不含现代独有的 stray/bogged/wither_skeleton/husk/drowned/phantom 等。
	 * {@code ZOMBIFIED_PIGLIN} 为 R196 {@code tn extends tw} 的载体；普通僵尸/村民僵尸按注册身份列举，
	 * 不由现代 {@code Zombie} 整个继承树泛化。
	 */
	public static boolean isR196Undead(Entity entity) {
		if (entity == null) {
			return false;
		}

		if (entity.getType() == net.minecraft.world.entity.EntityTypes.WITHER) {
			return true; // sm
		}

		return entity.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE
				|| entity.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE_VILLAGER
				|| entity.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIFIED_PIGLIN
				|| entity instanceof MiteRevenant
				|| isR196Tr(entity)
				|| entity instanceof MiteShadow || entity instanceof MiteNightwing || entity instanceof MiteWight;
	}

	/**
	 * of:593-595 default = !undead, plus every isEntityBiologicallyAlive override:
	 * rv:36 (iron/snow golems), tg:462 (Enderman), tl:156 (magma cube),
	 * EntityEarthElemental:320 (including clay golem), EntityFireElemental:160,
	 * EntityHellhound:93. Invisible Stalker only uses Enderman as a modern carrier;
	 * its canonical class extends tm and retains the biologically-alive default.
	 */
	public static boolean isR196BiologicallyAlive(Entity entity) {
		if (entity == null || isR196Undead(entity)) {
			return false;
		}
		if (entity instanceof MiteEarthElemental || entity instanceof MiteFireElemental
				|| entity instanceof MiteHellhound) {
			return false;
		}
		return entity.getType() != net.minecraft.world.entity.EntityTypes.IRON_GOLEM
				&& entity.getType() != net.minecraft.world.entity.EntityTypes.SNOW_GOLEM
				&& entity.getType() != net.minecraft.world.entity.EntityTypes.ENDERMAN
				&& entity.getType() != net.minecraft.world.entity.EntityTypes.MAGMA_CUBE;
	}

	/** Transient tn.bt and non-decrementing tn.bs bridge shared by the two pigman mixins. */
	public interface PigmanAngerState {
		void mite$angerAt(net.minecraft.world.entity.LivingEntity target);
		void mite$tickAngerSound();
		/** canonical {@code tn.bs}（Anger）：{@code <1} 时索敌半径 /4（tn:69-71）。 */
		int mite$anger();
	}
}

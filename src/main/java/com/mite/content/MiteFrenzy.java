package com.mite.content;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * O-297（FS-AI-FRZ-01）：R196 的 {@code isFrenzied()} **唯一取用口**。
 *
 * <p>canonical 是**多态**的：
 * <ul>
 *   <li>{@code og.isFrenzied():1722-1724} = false（基类）；</li>
 *   <li>{@code tm.isFrenzied():258-261} = {@code world.isBloodMoon(true)}（血月 + 夜晚）；</li>
 *   <li>{@code tr.isFrenzied():384-386} = {@code isFrenziedByBoneLord() || super.isFrenzied()}
 *       —— 即 **骨骼领主 20 tick 狂暴 或 血月**。</li>
 * </ul>
 *
 * <p>端口原先所有消费点直接读 {@code MiteMoon.isFrenzied(level)}（只等价于 {@code tm} 那一支），
 * 于是"被领主点燃的 20 tick 狂暴"对 6 个消费点**全部无效**。本类把两支合起来，供消费点统一调用。
 */
public final class MiteFrenzy {
	private MiteFrenzy() {
	}

	/** canonical {@code tr:384-386}。 */
	public static boolean isFrenzied(Mob mob) {
		if (mob instanceof MiteFrenzied frenzied && frenzied.mite$isFrenziedByBoneLord()) {
			return true;
		}

		return hasR196BloodMoonFrenzy(mob) && MiteMoon.isFrenzied(mob.level());
	}

	/** R196 tm subclasses (nt registration), except tg:476-478. Host-only species are not tm. */
	public static boolean hasR196BloodMoonFrenzy(Mob mob) {
		var type = mob.getType();
		return type == EntityTypes.CREEPER || type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER
				|| type == EntityTypes.GIANT || type == EntityTypes.ZOMBIE || type == EntityTypes.ZOMBIE_VILLAGER
				|| type == EntityTypes.ZOMBIFIED_PIGLIN || type == EntityTypes.SILVERFISH || type == EntityTypes.BLAZE
				|| type == EntityTypes.WITHER || type == EntityTypes.WITCH || MiteEntityIdentity.isR196Tr(mob)
				|| mob instanceof MiteInfernalCreeper || mob instanceof MiteWoodSpider || mob instanceof MiteDemonSpider
				|| mob instanceof MiteSilverfish || mob instanceof MiteGhoul || mob instanceof MiteWight
				|| mob instanceof MiteRevenant || mob instanceof MiteShadow || mob instanceof MiteInvisibleStalker
				|| mob instanceof MiteEarthElemental || mob instanceof MiteFireElemental;
	}

	/** canonical {@code tr:376-381}：置 20 tick 狂暴，且**仅在无目标时**才继承施动者目标。 */
	public static void setFrenziedByBoneLord(Mob mob, LivingEntity target) {
		if (mob instanceof MiteFrenzied frenzied) {
			frenzied.mite$setFrenziedByBoneLordCountdown(20);

			if (mob.getTarget() == null) {
				mob.setTarget(target);
			}
		}
	}
}

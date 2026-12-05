package com.mite.content;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * canonical {@code oq.java:154-243} —— 狼的「威胁察觉 → 警告主人 → 锁敌 → 追击」链（O-287 第 2 半）。
 *
 * <p><b>运行时门</b>（{@code oq.c():194-208}，仅服务端）：已驯服 且（坐下 或 无攻击目标）且
 * {@code getTicksExistedWithOffset() % 10 == 0}（= {@code ticksExisted + entityId * 47}，{@code nn:308-310}）
 * 且 <b>{@code Math.random() < 0.25}</b>（**全局**随机，不消耗实体随机序列）且最近玩家距离 {@code <= 16}
 * → 在 {@code boundingBox.expand(16, 8, 16)} 内找第一个威胁：{@code warnOwner()} 然后
 * {@code setThreateningEntity()} 并 {@code break}。
 *
 * <p><b>冷却</b>（{@code :210-216}）：{@code threatening_entity_countdown} 每 tick 递减，到 0 清空；
 * {@code setThreateningEntity:224-233} 设 {@code (ab.nextInt(10)+5)*10}（**实体**随机，这里唯一一次）。
 * {@code getThreateningEntity:235-243} 在死亡 / 冷却为 0 / 已有 {@code getTarget()} 时返回 null。
 *
 * <p><b>追击</b>（{@code :218-220} + {@code pe:51-59}）：非空时看向/走向该实体。R196 的速度参数是
 * {@code 10.0F}（R196 {@code PathNavigate} 自己的量纲），现代 {@code Navigation.moveTo} 用 1.0 量纲 ⇒
 * **登记**：速度值按现代量纲取 {@link #NAVIGATION_SPEED}，不是 R196 的 10.0F（两者不可直接比较）。
 */
public final class MiteWolfThreat {
    /** R196 {@code oq.c():219} 的速度参数 10.0F 与 {@code bp()}=40；现代导航量纲下取 1.0。 */
    public static final double NAVIGATION_SPEED = 1.0D;

    private MiteWolfThreat() {
    }

    /**
     * R196 {@code oq.isAThreat:154-182}。
     *
     * <p>{@code th} is the canonical hostile marker, mapped by explicit inheritance families.
     * {@code EntityEarthElemental -> EntityAnimalWatcher -> tm implements th}, and
     * {@code EntityFireElemental -> tm}; their host classes extend IronGolem, so they
     * need explicit entries. MiteClayGolem inherits the earth entry. Registry namespace
     * and the host IronGolem base do not define membership.
     * See {@code EntityEarthElemental:1}, {@code EntityAnimalWatcher:1},
     * {@code EntityFireElemental:1}, {@code tm:3}, {@code sk:3} (EnderDragon),
     * and {@code abw:4592-4609}.
     */
    public static boolean isAThreat(Wolf wolf, LivingEntity candidate, LivingEntity owner) {
        if (candidate == wolf || !candidate.isAlive()) {
            return false;
        }

        if (!isMiteNative(candidate)) {
            return false;
        }

        if (candidate instanceof AbstractHorse horse && horse.getTemper() < 3) {
            return false;           // oq:163-167（rs.bT() = 驯服度 < 3）
        }

        if (candidate instanceof Wolf other) {
            if (other.getOwner() == wolf.getOwner()) {
                return false;       // oq:172-177（同一主人）
            }
        }

        Entity target = candidate instanceof Mob mob ? mob.getTarget() : null;

        if (target != wolf && target != owner) {
            return false;           // oq:179-181：只关心「正在攻击本人或主人」的目标
        }

        return wolf.hasLineOfSight(candidate);   // oq:181 l().a(entity) = EntitySenses.canSee
    }

    /** {@code th} 的端口映射（见 {@link #isAThreat} 的登记）。 */
    public static boolean isMiteNative(LivingEntity entity) {
        // F5-11/F6-07: single th (IMob) predicate shared with MiteR196ThTargets.
        return MiteR196ThTargets.isThTarget(entity)
                || entity instanceof MiteEarthElemental
                || entity instanceof MiteFireElemental;
    }

    /** {@code oq.c():201} 的 {@code world.b(this, E.b(16,8,16))}。 */
    public static AABB threatSearchBox(Wolf wolf) {
        return wolf.getBoundingBox().inflate(16.0D, 8.0D, 16.0D);
    }

    /** {@code oq.c():198} 的 {@code distanceToNearestPlayer() <= 16.0}。 */
    public static boolean hasPlayerWithin16(Wolf wolf) {
        Level level = wolf.level();
        return level.getNearestPlayer(wolf, 16.0D) != null;
    }

    /** {@code oq.c():196} 的 {@code getTicksExistedWithOffset() % 10 == 0}。 */
    public static boolean threatTick(Wolf wolf) {
        return (wolf.tickCount + wolf.getId() * 47) % 10 == 0;
    }

    /** {@code oq.c():197}：全局 {@code Math.random()}，不消耗实体随机。 */
    public static boolean threatRoll() {
        return Math.random() < 0.25D;
    }

    /** {@code oq:224-233} 的冷却：(ab.nextInt(10)+5)*10，消耗一次实体随机。 */
    public static int threateningCountdown(Wolf wolf) {
        return (wolf.getRandom().nextInt(10) + 5) * 10;
    }
}

package com.mite.content;

import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.Vec3;

/**
 * R196 发射器经验瓶：canonical {@code gz extends gl extends bh}。
 *
 * <ul>
 * <li>{@code any.a(source)}（{@code any.java:174-180}）：出生点 = 方块中心 + {@code 0.7 * facing}，**没有**额外 Y 偏移
 *     （26.3 {@code DispenserBlock.getDispensePosition(source,0.7,new Vec3(0,0.1,0))} 多 0.1 ⇒ A-167）；</li>
 * <li>{@code gl.b}（{@code gl.java:3-9}）：瞄准向量 = {@code (facing.x, facing.y + 0.1F, facing.z)}，即固定向上偏置
 *     （26.3 直接用 facing 三分量 ⇒ A-168）；</li>
 * <li>{@code uq.c}（{@code uq.java:83-97}）：归一化后每轴加 {@code nextGaussian()*0.0075F*spread}，再乘速度；
 *     经验瓶速度 = {@code gl.b()*1.25 = 1.375}、散布 = {@code gl.a()*0.5 = 3.0}
 *     （{@code gz.java:8-14}）；26.3 用 triangle 抽样 ⇒ A-166；</li>
 * <li>{@code gl.a(source)}（{@code gl.java:16-18}）只发 event 1002（发射音），{@code bh.a}（{@code bh.java:38-40}）
 *     再发 event 2000，data 为二维编码 {@code facing.x+1 + (facing.z+1)*3}（{@code bh.java:55-57}）。</li>
 * </ul>
 */
public final class MiteExperienceBottleDispenser implements DispenseItemBehavior {
    /** gl.b() * 1.25F（gz:12-14）。 */
    private static final float SPEED = 1.1F * 1.25F;
    /** gl.a() * 0.5F（gz:8-10）：wander，供 uq.c 的高斯散布使用。 */
    private static final float SPREAD = 6.0F * 0.5F;
    /** gl.java:6：facing.y + 0.1F 的固定向上偏置。 */
    private static final double AIM_UP_BIAS = 0.1F;
    /** any.java:176-178：0.7 * facing。 */
    private static final double SPAWN_OFFSET = 0.7;

    private static final MiteExperienceBottleDispenser INSTANCE = new MiteExperienceBottleDispenser();

    private MiteExperienceBottleDispenser() {
    }

    public static void register() {
        DispenserBlock.registerBehavior(Items.EXPERIENCE_BOTTLE, INSTANCE);
    }

    @Override
    public ItemStack dispense(BlockSource source, ItemStack dispensed) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        Vec3 spawn = source.center().add(
                facing.getStepX() * SPAWN_OFFSET,
                facing.getStepY() * SPAWN_OFFSET,
                facing.getStepZ() * SPAWN_OFFSET);

        ThrownExperienceBottle bottle = new ThrownExperienceBottle(
                level, spawn.x, spawn.y, spawn.z, dispensed.copyWithCount(1));

        // gl:6 with uq:83-97: normalise (facing.x, facing.y + 0.1, facing.z), add one Gaussian per axis, scale by speed.
        double vx = facing.getStepX();
        double vy = facing.getStepY() + AIM_UP_BIAS;
        double vz = facing.getStepZ();
        double length = Math.sqrt(vx * vx + vy * vy + vz * vz);
        vx /= length;
        vy /= length;
        vz /= length;
        // uq:89-91：抖动取自刚生成的投掷物自身随机源，不是世界随机。
        var random = bottle.getRandom();
        vx = (vx + random.nextGaussian() * 0.0075F * SPREAD) * SPEED;
        vy = (vy + random.nextGaussian() * 0.0075F * SPREAD) * SPEED;
        vz = (vz + random.nextGaussian() * 0.0075F * SPREAD) * SPEED;
        bottle.setDeltaMovement(vx, vy, vz);
        bottle.setYRot((float) (Math.atan2(vx, vz) * 180.0 / Math.PI));
        bottle.setXRot((float) (Math.atan2(vy, Math.sqrt(vx * vx + vz * vz)) * 180.0 / Math.PI));
        level.addFreshEntity(bottle);

        dispensed.shrink(1);
        // gl.a: 1002 instead of the default 1000 click; bh.a(source, facing): 2000 with the legacy 2D payload.
        level.levelEvent(1002, source.pos(), 0);
        level.levelEvent(2000, source.pos(), smokeData(facing));
        return dispensed;
    }

    /** bh.java:55-57 {@code facing.c() + 1 + (facing.e() + 1) * 3}. */
    public static int smokeData(Direction facing) {
        return facing.getStepX() + 1 + (facing.getStepZ() + 1) * 3;
    }
}

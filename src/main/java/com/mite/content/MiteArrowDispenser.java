package com.mite.content;

import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.Vec3;

/** R196 ItemArrow/gr/gl/uh dispenser producer. Registration follows MiteArrows.register(). */
public final class MiteArrowDispenser implements DispenseItemBehavior {
    private static final MiteArrowDispenser INSTANCE = new MiteArrowDispenser();

    private MiteArrowDispenser() {
    }

    /** gq:3-9 / ItemArrow:88-90: register by the actual ten item identities. */
    public static void register() {
        for (Item item : MiteArrows.ARROWS.values()) {
            DispenserBlock.registerBehavior(item, INSTANCE);
        }
    }

    /** gr:9-13 / gl:3-16 / uh:162-189,683-687. */
    @Override
    public ItemStack dispense(BlockSource source, ItemStack dispensed) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        Position spawn = DispenserBlock.getDispensePosition(source);
        ItemStack single = dispensed.copyWithCount(1);
        Arrow arrow = new Arrow(level, spawn.x(), spawn.y(), spawn.z(), single, null);
        arrow.pickup = AbstractArrow.Pickup.ALLOWED;
        arrow.setBaseDamage(MiteArrows.arrowDamage(single));
        ((MiteArrowDispenserSource) (Object) arrow).mite$setShotByDispenser(true);

        // gl:8 performs int+float before widening the vertical aim to double.
        Vec3 movement = MiteProjectileFlight.r196ArrowMovement(arrow,
                facing.getStepX(), facing.getStepY() + 0.1F, facing.getStepZ(), 1.1F, 6.0F);
        arrow.setDeltaMovement(movement);
        float horizontal = (float) Math.sqrt(movement.x * movement.x + movement.z * movement.z);
        arrow.setYRot((float) (Math.atan2(movement.x, movement.z) * 180.0 / Math.PI));
        arrow.setXRot((float) (Math.atan2(movement.y, horizontal) * 180.0 / Math.PI));
        arrow.yRotO = arrow.getYRot();
        arrow.xRotO = arrow.getXRot();
        // A new arrow's life is already zero. Scale after computing the original rotations.
        arrow.setDeltaMovement(movement.scale(2.0F));
        // Modern tracking adaptation, not an R196 persistent field or random call.
        arrow.needsSync = true;

        level.addFreshEntity(arrow);
        dispensed.shrink(1);
        level.levelEvent(1002, source.pos(), 0);
        level.levelEvent(2000, source.pos(), facing.getStepX() + 1 + (facing.getStepZ() + 1) * 3);
        return dispensed;
    }
}

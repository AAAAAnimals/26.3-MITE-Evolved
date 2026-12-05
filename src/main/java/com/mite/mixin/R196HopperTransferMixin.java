package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mite.content.MiteFurnaceHeat;
import com.mite.content.MiteR196BlockFaces;
import com.mite.content.MiteSmelting;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** A-372 / A-380 only. Canonical asi:174-235; other asi/container/cooldown differences remain separate. */
@Mixin(HopperBlockEntity.class)
public abstract class R196HopperTransferMixin {
    @WrapOperation(method = "tryTakeInItemFromSlot(Lnet/minecraft/world/level/block/entity/Hopper;Lnet/minecraft/world/Container;ILnet/minecraft/core/Direction;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Container;getItem(I)Lnet/minecraft/world/item/ItemStack;"), require = 1)
    private static ItemStack mite$r196RememberSource(Container source, int slot, Operation<ItemStack> original,
            @Share("mite$r196TransferItem") LocalRef<ItemStack> prototype) {
        ItemStack stack = original.call(source, slot);
        // The real singleton getItem call remains singleton. removeItem may empty its returned alias later.
        prototype.set(stack.copyWithCount(1));
        return stack;
    }

    @WrapOperation(method = "tryTakeInItemFromSlot(Lnet/minecraft/world/level/block/entity/Hopper;Lnet/minecraft/world/Container;ILnet/minecraft/core/Direction;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Container;setChanged()V"), require = 1)
    private static void mite$r196ExperienceBeforeSourceDirty(Container source, Operation<Void> original,
            @Local(argsOnly = true) Hopper hopper,
            @Share("mite$r196TransferItem") LocalRef<ItemStack> prototype) {
        mite$r196FurnaceExperience(hopper, prototype.get());
        original.call(source); // asi:234 follows the optional single orb creation and world insertion.
    }

    @Unique
    private static void mite$r196FurnaceExperience(Hopper hopper, ItemStack prototype) {
        Level level = hopper instanceof HopperBlockEntity fixed ? fixed.getLevel()
                : hopper instanceof MinecartHopper cart ? cart.level() : null;
        if (level == null || level.isClientSide()) return;
        BlockPos above = BlockPos.containing(hopper.getLevelX(), hopper.getLevelY(), hopper.getLevelZ()).above();
        // aok identity is mapped by the existing seven-entry MITE furnace registration, not the source BE type.
        if (MiteFurnaceHeat.furnaceMaxHeat(level.getBlockState(above).getBlock()) <= 0) return;
        int reward = MiteSmelting.experienceReward(prototype, 1);
        if (reward <= 0) return;
        // asi:223 reads the furnace/facing again AFTER the positive reward check.
        BlockPos furnacePos = BlockPos.containing(hopper.getLevelX(), hopper.getLevelY(), hopper.getLevelZ()).above();
        BlockState furnace = level.getBlockState(furnacePos);
        BlockPos front = furnacePos.relative(furnace.getValue(AbstractFurnaceBlock.FACING));
        ExperienceOrb orb = new ExperienceOrb(level, front.getX() + 0.5, front.getY() + 0.5, front.getZ() + 0.5, reward);
        // oa:12-23 constructor motion is already restored by R196ExperienceOrbInitializationMixin.
        orb.setDeltaMovement(orb.getDeltaMovement().scale(0.2F));
        level.addFreshEntity(orb);
    }

    // These three unique call sites form the ONE existing no-container branch condition.
    // The resulting expression is true && bottomFace && !false: no grid/tag exception remains,
    // no second source lookup is introduced, and inventory-present control flow is untouched.
    @WrapOperation(method = "suckInItems(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/entity/Hopper;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/Hopper;isGridAligned()Z"), require = 1)
    private static boolean mite$r196UseBottomFaceGate(Hopper hopper, Operation<Boolean> original) {
        return true;
    }

    @WrapOperation(method = "suckInItems(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/entity/Hopper;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;isCollisionShapeFullBlock(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z"), require = 1)
    private static boolean mite$r196BottomFace(BlockState state, BlockGetter level, BlockPos pos, Operation<Boolean> original) {
        return MiteR196BlockFaces.isBottomFlatAndSolid(state);
    }

    @WrapOperation(method = "suckInItems(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/entity/Hopper;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"), require = 1)
    private static boolean mite$r196NoModernTagException(BlockState state, TagKey<Block> tag, Operation<Boolean> original) {
        return false;
    }

    // P2 append-only: asi:309-315 resets every successful receiver hopper, not only an empty one.
    @WrapOperation(method = "tryMoveInItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Container;isEmpty()Z"), require = 1)
    private static boolean mite$r196UnconditionalReceiverGate(Container receiver, Operation<Boolean> original) {
        return receiver instanceof HopperBlockEntity || original.call(receiver);
    }

    @WrapOperation(method = "tryMoveInItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;isOnCustomCooldown()Z"), require = 1)
    private static boolean mite$r196NoCustomReceiverGate(HopperBlockEntity receiver, Operation<Boolean> original) {
        return false;
    }

    @WrapOperation(method = "tryMoveInItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;setCooldown(I)V"), require = 1)
    private static void mite$r196ReceiverEightAndDirty(HopperBlockEntity receiver, int nativeCooldown, Operation<Void> original) {
        original.call(receiver, 8);
        receiver.setChanged(); // asi:312; the existing common Container.setChanged is the second call (asi:315).
        // Native HBE.setItem/removeItem overrides have no dirty; generic BaseContainer dispatch is a separate domain.
    }

    @WrapOperation(method = "getBlockContainer(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/Container;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/ChestBlock;getContainer(Lnet/minecraft/world/level/block/ChestBlock;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Z)Lnet/minecraft/world/Container;"), require = 1)
    private static Container mite$r196ResolveChestBlocker(net.minecraft.world.level.block.ChestBlock block,
            BlockState state, Level level, BlockPos pos, boolean ignoreBeingBlocked, Operation<Container> original,
            @Local(ordinal = 0) Container rawContainer) {
        // asi:344-348 excludes BOTH strongbox identities from ordinary Chest conversion, not from the inventory result.
        if (rawContainer instanceof com.mite.content.MiteStrongboxBlockEntity
                || block instanceof com.mite.content.MiteStrongboxBlock) return rawContainer;
        return original.call(block, state, level, pos, false);
    }
}

package com.mite.content;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.Prediction;

/** Canonical yi:27-41 / abw:5954-5964 / ud:800-825; ordinary iron milk only. */
public final class R196MilkBucketFireFallback {
    private R196MilkBucketFireFallback() {
    }

    /** Use the already computed result; never repeat canConsume or canIngest. */
    public static InteractionResult afterStartConsuming(InteractionResult original, Level level,
            Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (original != InteractionResult.FAIL || !stack.is(Items.MILK_BUCKET)) {
            return original;
        }
        MiteRaycastCollision hit = MiteRaycast.getSelectedObject(level, player, true, false, null);
        if (hit == null || hit.blockHit() == null || hit.neighbor() == null
                || !level.getBlockState(hit.neighbor()).is(Blocks.FIRE)) {
            return original;
        }
        if (!level.isClientSide()) {
            // yi passes null: block smoke/steam only, no entity quench effect.
            MiteAncientMetalBucket.douseFire(level, hit.neighbor(), null);
            if (!player.isCreative()) {
                convertOne(player, hand, stack);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * ud.convertOneItem: restock before decrement, then merge-or-replace.
     * Main-hand count1 is the normal R196 domain. Offhand is a modern adapter;
     * it uses that hand's slot and deliberately never emits a main-hand restock.
     * Overstacked milk is defensive control only, not a normal obtainable stack.
     */
    private static void convertOne(Player player, InteractionHand hand, ItemStack stack) {
        ItemStack product = new ItemStack(Items.BUCKET);
        if (stack.getCount() == 1 && hand == InteractionHand.MAIN_HAND
                && player instanceof ServerPlayer serverPlayer) {
            Identifier sentId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (sentId != null) {
                ServerPlayNetworking.send(serverPlayer, new MiteAutoSwitchPayload(sentId, 0));
            }
        }
        stack.shrink(1);
        if (!stack.isEmpty() || canCompletelyMergeIntoMain(player, product)) {
            if (stack.isEmpty()) {
                player.setItemInHand(hand, ItemStack.EMPTY);
            }
            addToMainOrDrop(player, product);
        } else {
            player.setItemInHand(hand, product);
        }
        player.getInventory().setChanged();
    }

    /**
     * ud:38 -> ye:451-499: ignore count and ordinary tag compound, retain
     * item/subtype/damage/artifact. BUCKET has no quality (yc:1288; ye:1049),
     * so even an injected QUALITY component must not add a quality restriction.
     * The subtype/artifact keys follow the existing MiteAnvilMenuMixin adapter.
     * Grow the existing stack without replacing any of its other components.
     */
    private static boolean sameLegacyBucketIdentity(ItemStack existing, ItemStack product) {
        if (!existing.is(product.getItem()) || existing.getDamageValue() != product.getDamageValue()) {
            return false;
        }
        var existingTag = existing.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag();
        var productTag = product.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag();
        return existingTag.getIntOr("subtype", 0) == productTag.getIntOr("subtype", 0)
                && existingTag.getBooleanOr("is_artifact", false) == productTag.getBooleanOr("is_artifact", false);
    }

    private static boolean canCompletelyMergeIntoMain(Player player, ItemStack product) {
        Inventory inventory = player.getInventory();
        int remaining = product.getCount();
        for (int slot = 0; slot < 36 && slot < inventory.getContainerSize(); slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (!existing.isEmpty() && sameLegacyBucketIdentity(existing, product)) {
                remaining -= Math.max(0, existing.getMaxStackSize() - existing.getCount());
                if (remaining <= 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void addToMainOrDrop(Player player, ItemStack product) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < 36 && slot < inventory.getContainerSize() && !product.isEmpty(); slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (!existing.isEmpty() && sameLegacyBucketIdentity(existing, product)) {
                int move = Math.min(product.getCount(), Math.max(0, existing.getMaxStackSize() - existing.getCount()));
                existing.grow(move);
                product.shrink(move);
            }
        }
        for (int slot = 0; slot < 36 && slot < inventory.getContainerSize() && !product.isEmpty(); slot++) {
            if (inventory.getItem(slot).isEmpty()) {
                inventory.setItem(slot, product.copy());
                product.setCount(0);
            }
        }
        if (!product.isEmpty()) {
            player.drop(product, false, Prediction.SERVER_ONLY);
        }
    }
}

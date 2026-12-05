package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** jv:634-646 / ss:114-124. Only exclusive snow/crafted_snow/ice materials melt. */
public final class MiteSnowMelt {
    private MiteSnowMelt() {}

    public static boolean eligible(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var materials = MiteItemDissolve.portMaterials(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (materials.isEmpty()) return false;
        String first = materials.getFirst();
        if (!first.equals("snow") && !first.equals("crafted_snow") && !first.equals("ice")) return false;
        for (String material : materials) if (!material.equals(first)) return false;
        return true;
    }

    public static void tickPlayer(ServerPlayer player) {
        float temperature = player.isOnFire() ? 20.0F
                : MiteAgricultureClimate.temperature(player.level(), player.blockPosition());
        float chance = MiteSnowMeltContract.chance(temperature);
        if (!(chance > 0.0F)) return;
        var random = MiteR196EntityRandom.of(player);
        var inventory = player.getInventory();
        var items = inventory.getNonEquipmentItems();
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (!eligible(stack)) continue;
            int lost = MiteSnowMeltContract.disappeared(stack.getCount(), chance, random::nextFloat);
            if (lost > 0) {
                stack.shrink(lost);
                if (stack.isEmpty()) inventory.setItem(i, ItemStack.EMPTY);
                inventory.setChanged();
            }
        }
    }

    public static void tickItem(ItemEntity item) {
        if (!(item.level() instanceof ServerLevel level) || item.isRemoved()) return;
        float chance = MiteSnowMeltContract.chance(MiteAgricultureClimate.temperature(level, item.blockPosition()));
        ItemStack stack = item.getItem();
        if (!(chance > 0.0F) || !eligible(stack)) return;
        int lost = MiteSnowMeltContract.disappeared(stack.getCount(), chance, MiteR196EntityRandom.of(item)::nextFloat);
        if (lost == 0) return;
        ItemStack melted = stack.copy();
        melted.shrink(lost);
        item.setItem(melted);
        if (melted.isEmpty()) {
            MiteItemDissolve.vanishFx(level, item);
            item.discard();
        }
    }
}

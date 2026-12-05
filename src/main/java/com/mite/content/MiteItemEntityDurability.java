package com.mite.content;

import com.mite.mixin.ItemEntityHealthAccessor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** ss:391-414 / ye:268-298. Shared by normal, explosive and gel damage. */
public final class MiteItemEntityDurability {
    private MiteItemEntityDurability() {}

    public static float scaledDamage(ItemStack stack, float damage) {
        float scaled = damage * 20.0F * 5.0F;
        var equipment = stack.get(DataComponents.EQUIPPABLE);
        boolean armor = equipment != null && (equipment.slot() == EquipmentSlot.HEAD
            || equipment.slot() == EquipmentSlot.CHEST || equipment.slot() == EquipmentSlot.LEGS
            || equipment.slot() == EquipmentSlot.FEET);
        if (armor) scaled *= 128.0F / 6400.0F; // wh: average iron chestplate / iron sword.
        else if (!MiteTools.isXjTool(stack.getItem()) && MiteToolStats.of(stack) == null) scaled = damage;
        return scaled < 1.0F ? 1.0F : scaled;
    }

    /** Returns itemWasDestroyed; caller retains its own canonical FX/removal ordering. */
    public static boolean apply(ServerLevel level, ItemEntity entity, float damage) {
        ItemStack stack = entity.getItem();
        if (!stack.isDamageableItem()) throw new IllegalArgumentException("non-durable item");
        int amount = Math.round(scaledDamage(stack, damage));
        // Registered R196UnbreakingMixin uses independent new Random, per point.
        amount = EnchantmentHelper.processDurabilityChange(level, stack, amount);
        boolean destroyed = false;
        if (amount > 0) {
            ItemStack changed = stack.copy();
            changed.setDamageValue(stack.getDamageValue() + amount);
            destroyed = changed.getDamageValue() >= changed.getMaxDamage();
            entity.setItem(changed);
            stack = changed;
        }
        // Deliberately DAMAGE, not remaining durability: ss:410 / ye.k():222-224.
        int health = destroyed ? 0 : Math.max(1, 5 * stack.getDamageValue() / stack.getMaxDamage());
        ((ItemEntityHealthAccessor)(Object)entity).mite$setHealth(health);
        return destroyed;
    }
}

package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** vg.a and vf.canPlayerAddIngredients; player menu gate, never a hopper gate. */
public final class MiteW10BrewingIngredientSlot extends Slot {
    private static java.util.function.BooleanSupplier clientSkillsEnabled = () -> false;
    public static void setClientSkillsEnabledSupplier(java.util.function.BooleanSupplier supplier) {
        clientSkillsEnabled = supplier;
    }
    private final Slot delegate;
    private final Player player;
    public MiteW10BrewingIngredientSlot(Slot delegate, Player player) {
        super(delegate.container, delegate.getContainerSlot(), delegate.x, delegate.y);
        this.delegate = delegate;
        this.player = player;
        this.index = delegate.index;
    }
    @Override public boolean mayPlace(ItemStack stack) {
        boolean enabled = player.level() instanceof ServerLevel level
                ? MiteSkillSettings.of(level).skillsEnabled() : clientSkillsEnabled.getAsBoolean();
        if (enabled && (!(player instanceof com.mite.player.MitePlayerData data) || !data.mite$hasSkill(MiteSkill.BREWING)))
            return false;
        return delegate.mayPlace(stack);
    }
}

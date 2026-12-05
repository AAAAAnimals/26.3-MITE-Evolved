package com.mite.mixin.client;

import com.mite.content.MiteCraftingFXPayload;
import com.mite.content.MiteCraftingGate;
import com.mite.content.MiteCraftingTier;
import com.mite.content.MiteItemEffects;
import com.mite.food.MiteFoodData;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** uf.l_:338-339 -> MITEContainerCrafting.onUpdate:72-90, before Player's normal tick. */
@Mixin(Player.class)
public abstract class R196W10CraftingFXClientMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void mite$clientCraftingEffect(CallbackInfo ci) {
        if (!((Object) this instanceof LocalPlayer player)
                || !(player.containerMenu instanceof AbstractCraftingMenu menu)
                || !(menu instanceof MiteCraftingTier tier)) return;

        if (com.mite.client.MiteW10CraftingClientRecipes.isReceived()) {
            MiteCraftingGate.updateState(menu, player);
        }
        if (!MiteCraftingGate.canPlayerCraft(menu, player)) {
            tier.mite$clearCrafting();
        }
        if (tier.mite$isCraftingProceed()
                && player.getFoodData() instanceof MiteFoodData food && food.mite$stats().hasFoodEnergy()) {
            ItemStack product = menu.getSlot(0).getItem();
            if (MiteItemEffects.hasCraftingEffect(product)
                    && player.tickCount % 5 == 0 && player.getRandom().nextInt(5) == 0) {
                // R196 embeds just item_stack.d, not its count/quality/NBT; discard those components.
                ClientPlayNetworking.send(new MiteCraftingFXPayload(player.getId(), new ItemStack(product.getItem())));
            }
        }
        com.mite.client.MiteW10CraftingClientProtocol.tick(menu, player);
    }
}

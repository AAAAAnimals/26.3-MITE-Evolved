package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mite.content.MiteAutoSwitchPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.function.Consumer;

/** ud:812-814 / ye:342-348: record the exhausted held item, including blocks and broken tools. */
@Mixin(ItemStack.class)
public abstract class R196RestockExhaustionMixin {
    @Unique
    private static void mite$notifyExhausted(Player player, ItemStack before, ItemStack after) {
        if (player instanceof ServerPlayer server && !server.isCreative() && !before.isEmpty()
                && !before.isDamageableItem() && !(before.getItem() instanceof com.mite.content.MiteBowlItem)
                && after.isEmpty()) {
            ServerPlayNetworking.send(server, new MiteAutoSwitchPayload(BuiltInRegistries.ITEM.getKey(before.getItem()), 0));
        }
    }

    @WrapMethod(method = "useOn")
    private InteractionResult mite$blockExhaustion(UseOnContext context, Operation<InteractionResult> original) {
        ItemStack self = (ItemStack) (Object) this;
        boolean held = context.getPlayer() != null && context.getHand() == InteractionHand.MAIN_HAND
                && context.getPlayer().getMainHandItem() == self;
        ItemStack before = held ? self.copy() : ItemStack.EMPTY;
        InteractionResult result = original.call(context);
        if (held && result.consumesAction()) mite$notifyExhausted(context.getPlayer(), before, self);
        return result;
    }

    @WrapMethod(method = "use")
    private InteractionResult mite$instantUseExhaustion(Level level, Player player, InteractionHand hand,
            Operation<InteractionResult> original) {
        ItemStack self = (ItemStack) (Object) this;
        ItemStack before = hand == InteractionHand.MAIN_HAND && player.getMainHandItem() == self ? self.copy() : ItemStack.EMPTY;
        InteractionResult result = original.call(level, player, hand);
        if (result.consumesAction()) mite$notifyExhausted(player, before, self);
        return result;
    }

    @Inject(method = "applyDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void mite$brokenToolSignal(int damage, ServerPlayer player, Consumer<ItemStack> onBreak, CallbackInfo ci) {
        ItemStack self = (ItemStack) (Object) this;
        if (player != null && !player.isCreative() && player.getMainHandItem() == self) {
            ServerPlayNetworking.send(player, new MiteAutoSwitchPayload(BuiltInRegistries.ITEM.getKey(self.getItem()), 0));
        }
    }
}

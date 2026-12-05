package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.R196MilkBucketFireFallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** R196 uf:2481-2540: rejected ingestion continues to yi.onItemRightClick. */
@Mixin(Item.class)
public abstract class R196MilkBucketFireFallbackMixin {
    @ModifyExpressionValue(
            method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/Consumable;startConsuming(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"),
            require = 1,
            allow = 1)
    private InteractionResult mite$r196MilkFireFallback(InteractionResult original, Level level,
            Player player, InteractionHand hand) {
        return R196MilkBucketFireFallback.afterStartConsuming(original, level, player, hand);
    }
}

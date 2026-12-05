package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A495, original finding domain: a normal survival player's first accepted hit on an ordinary
 * horizontal, non-map filled frame. Canonical oc.attackEntityFrom:170-179 destroys the frame;
 * od.b:37-52 requests the frame before drawing for the content. Keep the host admission and
 * existing whole-frame kill/markHurt/dropItem path rather than manufacturing a second drop.
 *
 * <p>This deliberately leaves maps (host onKilled removes map data before drop), creative,
 * explosions, glow/vertical frames, and non-player damage on their existing paths. It does not
 * claim a port of canonical drop motion, item-entity RNG, grace, or the entire melee dispatcher.
 */
@Mixin(ItemFrame.class)
public abstract class R196ItemFrameHitRecoveryMixin {
    @ModifyExpressionValue(
            method = "hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/decoration/ItemFrame;shouldDamageDropItem(Lnet/minecraft/world/damagesource/DamageSource;)Z"),
            require = 1, allow = 1)
    private boolean mite$r196ItemFrameHitRecovery(boolean dropsOnlyContent,
            ServerLevel level, DamageSource source) {
        ItemFrame self = (ItemFrame) (Object) this;
        if (dropsOnlyContent && self.getType() == EntityTypes.ITEM_FRAME
                && self.getDirection().getAxis().isHorizontal() && !self.hasFramedMap()
                && !source.is(DamageTypeTags.IS_EXPLOSION)
                && source.getEntity() instanceof Player player
                && source.getDirectEntity() == player && !player.hasInfiniteMaterials()) {
            return false;
        }
        return dropsOnlyContent;
    }
}

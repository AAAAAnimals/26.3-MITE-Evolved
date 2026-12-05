package com.mite.mixin;

import com.mite.content.MiteItemEntityDurability;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ss:391-414: durable drops lose stack durability, never generic entity health. */
@Mixin(ItemEntity.class)
public abstract class R196ItemEntityDurabilityMixin {
    /** ang:147 -> ss:356 -> nn:1667/2764 rejects cactus before health or stack durability. */
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void mite$cactusImmunity(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        if (source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS)) cir.setReturnValue(false);
    }

    @Inject(method = "hurtServer", at = @At(value = "FIELD",
        target = "Lnet/minecraft/world/entity/item/ItemEntity;health:I", opcode = 180, ordinal = 0), cancellable = true)
    private void mite$durableDamage(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        ItemEntity self = (ItemEntity)(Object)this;
        if (!self.getItem().isDamageableItem()) return;
        if (MiteItemEntityDurability.apply(level, self, damage)) {
            self.getItem().onDestroyed(self);
            self.discard();
        }
        cir.setReturnValue(true);
    }
}

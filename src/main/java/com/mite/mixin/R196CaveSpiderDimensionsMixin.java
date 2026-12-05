package com.mite.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** te:3 -> EntityArachnid:6; inherited of.f:2301-2302 supplies height * 0.85F. */
@Mixin(EntityTypes.class)
public abstract class R196CaveSpiderDimensionsMixin {
    /** The sole host register overload builds the supplied mutable builder after this HEAD callback. */
    @Inject(method = "register(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/entity/EntityType$Builder;)Lnet/minecraft/world/entity/EntityType;",
            at = @At("HEAD"))
    private static void mite$caveSpiderDimensions(ResourceKey<EntityType<?>> id, EntityType.Builder<?> builder,
            CallbackInfoReturnable<EntityType<?>> ci) {
        // Do not read EntityTypes.CAVE_SPIDER during EntityTypes.<clinit>.
        var name = id.identifier();
        if (name.getNamespace().equals("minecraft") && name.getPath().equals("cave_spider")) {
            builder.sized(1.4F * 0.7F, 0.9F * 0.7F).eyeHeight((0.9F * 0.7F) * 0.85F);
        }
        // A-419: R196 rq.java:10-12 adult chicken 0.3F x 0.7F (modern EntityTypes.java:289-296 is 0.4F x 0.7F);
        // rr.java cow 0.9F x 1.3F (modern 0.9F x 1.4F). Baby sizes are handled by the dimension mixins below.
        if (name.getNamespace().equals("minecraft") && name.getPath().equals("chicken")) {
            builder.sized(0.3F, 0.7F);
        }
        if (name.getNamespace().equals("minecraft") && name.getPath().equals("cow")) {
            // rr.java:4-6 height 1.3F; of.java:2301-2314 eye height = height * 0.85F (modern sets 1.3F).
            builder.sized(0.9F, 1.3F).eyeHeight(1.3F * 0.85F);
        }
    }
}

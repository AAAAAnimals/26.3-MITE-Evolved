package com.mite.mixin;

import com.mite.content.MitePaintings;
import com.mite.registry.MiteRegistryRemover;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** C6: physical painting registry set equals om:2-52, before network IDs freeze. */
@Mixin(MappedRegistry.class)
public abstract class R196PaintingRegistryMixin {
	@Shadow private ResourceKey<? extends Registry<?>> key;
	@Shadow private boolean frozen;

	@Inject(method = "freeze", at = @At("HEAD"))
	private void mite$canonicalPaintings(CallbackInfoReturnable<?> cir) {
		if (this.frozen || !Registries.PAINTING_VARIANT.equals(this.key)) return;
		Registry<?> registry = (Registry<?>)(Object)this;
		MiteRegistryRemover<?> remover = (MiteRegistryRemover<?>)(Object)this;
		for (var id : java.util.List.copyOf(registry.keySet())) {
			if (!MitePaintings.IDS.contains(id)) remover.mite$remove(id);
		}
	}
}

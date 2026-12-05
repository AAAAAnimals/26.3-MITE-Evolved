package com.mite.mixin;

import com.mite.content.MitePaintings;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.decoration.painting.PaintingVariant;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ol:14-28: all fitting paintings, declaration order, rarity rejection sampling. */
@Mixin(Painting.class)
public abstract class R196PaintingPlacementMixin {
	@Inject(method = "create", at = @At("HEAD"), cancellable = true)
	private static void mite$selectCanonicalArt(Level level, BlockPos pos, Direction direction,
			CallbackInfoReturnable<Optional<Painting>> cir) {
		var registry = level.registryAccess().lookupOrThrow(Registries.PAINTING_VARIANT);
		var candidates = new ArrayList<MitePaintings.Art>();
		Holder<PaintingVariant> first = registry.getOrThrow(ResourceKey.create(Registries.PAINTING_VARIANT, MitePaintings.ARTS.getFirst().id()));
		Painting painting = new Painting(level, pos, direction, first);
		for (var art : MitePaintings.ARTS) {
			painting.setComponent(net.minecraft.core.component.DataComponents.PAINTING_VARIANT,
					registry.getOrThrow(ResourceKey.create(Registries.PAINTING_VARIANT, art.id())));
			if (painting.survives()) candidates.add(art);
		}
		if (candidates.isEmpty()) {
			cir.setReturnValue(Optional.empty());
			return;
		}
		MitePaintings.Art selected;
		do {
			selected = candidates.get(painting.getRandom().nextInt(candidates.size()));
		} while (candidates.size() != 1 && selected.rarity() > 1 && painting.getRandom().nextInt(selected.rarity()) != 0);
		painting.setComponent(net.minecraft.core.component.DataComponents.PAINTING_VARIANT,
				registry.getOrThrow(ResourceKey.create(Registries.PAINTING_VARIANT, selected.id())));
		cir.setReturnValue(Optional.of(painting));
	}
}

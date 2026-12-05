package com.mite.mixin;

import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 rx:223-243: ocelot's bespoke spawn gate. */
@Mixin(PathfinderMob.class)
public abstract class R196OcelotSpawnRulesMixin {
	@Inject(method = "checkSpawnRules", at = @At("HEAD"), cancellable = true)
	private void mite$r196OcelotSpawn(LevelAccessor level, EntitySpawnReason reason,
			CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof net.minecraft.world.entity.animal.feline.Ocelot self)) return;
		if (!(level instanceof ServerLevelAccessor server)) return;

		// rx:224: consume this draw before every other gate, including failure paths.
		if (server.getLevel().getRandom().nextInt(3) == 0) { // J12-03: rx:224 world RNG this.q.s, ==0 rejects
			cir.setReturnValue(false);
			return;
		}

		BlockState below = server.getLevel().getBlockState(self.blockPosition().below());
		boolean ground = below.is(Blocks.GRASS_BLOCK) || below.is(BlockTags.LEAVES);
		boolean clear = server.getLevel().noCollision(self, self.getBoundingBox())
				&& server.getLevel().getFluidState(self.blockPosition()).isEmpty();
		boolean height = self.getY() >= 63.0D;
		cir.setReturnValue(height && ground && clear);
	}
}

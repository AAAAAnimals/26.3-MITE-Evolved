package com.mite.mixin;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep iron doors usable in host strongholds after the stone button is removed. */
@Mixin(targets = "net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces$StrongholdPiece")
abstract class R196StrongholdButtonMixin {
	@Redirect(method = "generateSmallDoor", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETSTATIC,
			target = "Lnet/minecraft/world/level/block/Blocks;STONE_BUTTON:Lnet/minecraft/world/level/block/Block;"),
			require = 2, allow = 2)
	private Block mite$woodButtonForIronDoor() {
		return Blocks.OAK_BUTTON;
	}
}

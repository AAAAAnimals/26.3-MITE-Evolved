package com.mite.mixin;

import com.mite.content.MiteOverworldChunkGenerator;
import com.mite.content.MiteStructureCoord;
import com.mite.content.MiteStructurePreparationService;
import com.mite.content.MiteWorldBinding;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** R196 xp:130 -> abw:5421 -> jr:232 -> aet:563 -> ain:84, using the bound owner. */
@Mixin(EnderEyeItem.class)
public abstract class R196EnderEyeStrongholdQueryMixin {
    @Redirect(
            method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;findNearestMapStructure(Lnet/minecraft/tags/TagKey;Lnet/minecraft/core/BlockPos;IZ)Lnet/minecraft/core/BlockPos;"),
            require = 1, allow = 1
    )
    private BlockPos mite$r196StrongholdQuery(ServerLevel serverLevel, TagKey<Structure> tag,
            BlockPos origin, int radius, boolean createReference,
            Level level, Player player, InteractionHand hand) {
        if (serverLevel.dimension().equals(Level.OVERWORLD)
                && serverLevel.getChunkSource().getGenerator() instanceof MiteOverworldChunkGenerator) {
            MiteStructurePreparationService service = MiteWorldBinding.structureService(serverLevel);
            if (service != null) {
                MiteStructureCoord target = service.nearestStronghold(
                        (int) player.getX(), (int) player.getY(), (int) player.getZ());
                return target == null ? null : new BlockPos(target.x, target.y, target.z);
            }
        }
        return serverLevel.findNearestMapStructure(tag, origin, radius, createReference);
    }
}

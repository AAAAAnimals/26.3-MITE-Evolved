package com.mite.mixin;

import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 EntityCubic extends og, not nk: its inherited spawn initialization is
 * og.java:1116-1119, which returns the incoming oi unchanged after the spawn bonus.
 * aci.java:152,277 deliberately carries that data across species in one pass.
 *
 * <p>26.3 inserts AgeableMob into the cube hierarchy. Its finalizeSpawn casts
 * groupData to AgeableMobGroupData and draws for a baby, neither of which exists
 * in the canonical cube chain. Bypass only that inserted parent for cubes;
 * still call Mob.finalizeSpawn so the canonical spawn-bonus hook runs once.
 * AbstractCubeMob's own {@code setSpawnSize} is cancelled separately by
 * {@code R196AbstractCubeMobMixin} (A-266): R196 samples the size in the entity
 * constructor with the entity RNG, before any spawn-space check.
 */
@Mixin(AgeableMob.class)
public abstract class R196CubeSpawnParentMixin extends Mob {
    protected R196CubeSpawnParentMixin(EntityType<? extends Mob> type, Level level) {
        super(type, level);
    }

    @Inject(method = "finalizeSpawn", at = @At("HEAD"), cancellable = true)
    private void mite$canonicalCubeParent(ServerLevelAccessor level, DifficultyInstance difficulty,
            EntitySpawnReason reason, SpawnGroupData groupData,
            CallbackInfoReturnable<SpawnGroupData> cir) {
        if ((Object) this instanceof AbstractCubeMob) {
            cir.setReturnValue(super.finalizeSpawn(level, difficulty, reason, groupData));
        }
    }
}

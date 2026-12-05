package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE R80.4：女巫被玩家攻击后会召集一群狼。出处：{@code tv.java:156-200}。
 *
 * <p>被玩家伤害后 60 tick 召唤 1–3 只狼到该玩家附近；狼被设为不消失并攻击该玩家。
 */
@Mixin(Witch.class)
public class WitchSummonWolvesMixin implements com.mite.content.MiteWitchSummonHolder {
	@Unique
	private int mite$summonCountdown;

	@Unique
	private boolean mite$hasSummoned;

	@Unique
	private LivingEntity mite$summonTarget;

	/** R196 {@code tv:31} / {@code tv:307-317}：召唤完成标记可持久化。 */
	@Override
	public boolean mite$hasSummonedWolves() {
		return this.mite$hasSummoned;
	}

	@Override
	public void mite$setHasSummonedWolves(boolean value) {
		this.mite$hasSummoned = value;
	}

    /** tv.c:131-154: remove the host water-breathing branch without consuming RNG. */
    @org.spongepowered.asm.mixin.injection.Redirect(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextFloat()F", ordinal = 0))
    private float mite$noWaterBreathingDraw(net.minecraft.util.RandomSource random) { return 1.0F; }

    @org.spongepowered.asm.mixin.injection.ModifyConstant(method = "aiStep",
            constant = @org.spongepowered.asm.mixin.injection.Constant(floatValue = 0.05F))
    private float mite$canonicalHealChance(float ignored) { return 0.01F; }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/monster/Witch;getLastDamageSource()Lnet/minecraft/world/damagesource/DamageSource;"))
    private net.minecraft.world.damagesource.DamageSource mite$onlyActualBurning(Witch self) { return null; }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextFloat()F", ordinal = 3))
    private float mite$twoSpeedBranches(net.minecraft.util.RandomSource random) {
        Witch self = (Witch) (Object) this;
        if (random.nextFloat() < 0.25F && mite$needsSpeed(self)) return 0.0F;
        return random.nextFloat() < 0.25F && mite$needsSpeed(self) ? 0.0F : 1.0F;
    }

    @Unique private static boolean mite$needsSpeed(Witch self) {
        return self.getTarget() != null && !self.hasEffect(net.minecraft.world.effect.MobEffects.SPEED)
                && self.getTarget().distanceToSqr(self) > 121.0;
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextFloat()F", ordinal = 4))
    private float mite$noDrinkSoundDraw(net.minecraft.util.RandomSource random) { return 0.0F; }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void mite$noExtraDrinkSound(net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity source,
            double x, double y, double z, net.minecraft.sounds.SoundEvent sound,
            net.minecraft.sounds.SoundSource category, float volume, float pitch) { }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/monster/Witch;gameEvent(Lnet/minecraft/core/Holder;)V"))
    private void mite$noExtraDrinkEvent(Witch self,
            net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent> event) { }

    @Inject(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/raid/Raider;aiStep()V"))
	private void mite$summonWolves(CallbackInfo ci) {
		Witch self = (Witch) (Object) this;

		if (self.level().isClientSide()) {
			return;
		}

		if (this.mite$summonCountdown > 0) {
			if (--this.mite$summonCountdown == 0) {
				this.mite$hasSummoned = mite$summon(self) > 0 || this.mite$hasSummoned;
			}
		} else if (!this.mite$hasSummoned && self.getLastHurtByMob() instanceof Player player) {
			this.mite$summonTarget = player;
			this.mite$summonCountdown = 60;
		}
	}

	private int mite$summon(Witch witch) {
        if (!(witch.level() instanceof ServerLevel level) || this.mite$summonTarget == null) return 0;
        LivingEntity target = level.getEntity(this.mite$summonTarget.getId()) instanceof LivingEntity living ? living : null;
        if (target == null || target.isRemoved()) return 0;
        int x = target.getBlockX(), y = net.minecraft.util.Mth.floor(target.getY()), z = target.getBlockZ();
        int maxWolves = witch.getRandom().nextInt(3) + 1, spawned = 0;
        for (int attempt = 0; attempt < 16; attempt++) {
            Wolf wolf = mite$createCloseWolf(level, x, y, z);
            if (wolf == null) continue;
            var path = com.mite.content.MiteNavigatorFlags.findWorldPath(wolf, new net.minecraft.core.BlockPos(x, y, z), 32);
            if (path == null || path.getEndNode() == null) continue;
            var end = path.getEndNode();
            if (com.mite.content.MiteAiWorld.distSqFromDeltasFloat(end.x - x, end.y - y, end.z - z) > 2.0) continue;
            com.mite.content.MiteDespawnCounter.refresh(wolf, -9600);
            level.addFreshEntity(wolf);
            // sf inherits og.a(oi):1116-1118; host Wolf.finalizeSpawn adds world-RNG variants/sounds.
            wolf.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).addOrReplacePermanentModifier(
                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            net.minecraft.resources.Identifier.withDefaultNamespace("random_spawn_bonus"),
                            wolf.getRandom().nextGaussian() * 0.05,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            ((com.mite.content.MiteWitchAlly) (Object) wolf).mite$setWitchAlly();
            wolf.setTarget(target);
            com.mite.content.MiteEntityFX.summoned(level, wolf);
            if (++spawned == maxWolves) break;
        }
        return spawned;
    }

    /** js:281-333 with the wolf/animal specialization; each call consumes one world index. */
    @Unique private static Wolf mite$createCloseWolf(ServerLevel level, int originX, int originY, int originZ) {
        int index = level.getRandom().nextInt();
        var table = com.mite.content.MiteRngTables.shared(level);
        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = table.intMax[++index & 32767] % 33 - 16;
            int dy = table.int7Minus3[++index & 32767];
            int dz = table.intMax[++index & 32767] % 33 - 16;
            int x = originX + dx, y = originY + dy, z = originZ + dz;
            for (int i = 0; i < 8 && com.mite.content.MiteAiWorld.isAirOrPassableBlock(level, x, y - 1, z, false); i++) y--;
            for (int i = 0; i < 8 && !com.mite.content.MiteAiWorld.isAirOrPassableBlock(level, x, y, z, false); i++) y++;
            double distance = com.mite.content.MiteAiWorld.distSqFromDeltasFloat(dx, y - originY, dz);
            if (distance < 64 || distance > 256
                    || !level.hasChunkAt(new net.minecraft.core.BlockPos(x, y - 1, z))
                    || !level.hasChunkAt(new net.minecraft.core.BlockPos(x, y, z))
                    || !level.hasChunkAt(new net.minecraft.core.BlockPos(x, y + 1, z))
                    || com.mite.content.MiteAiWorld.isAirOrPassableBlock(level, x, y - 1, z, true)
                    || !com.mite.content.MiteAiWorld.isAirOrPassableBlock(level, x, y, z, false)
                    || !com.mite.content.MiteAiWorld.isAirOrPassableBlock(level, x, y + 1, z, false)) continue;
            double[] resultingY = new double[1];
            if (!com.mite.content.MiteWorldGenSpawning.canCreatureTypeSpawnAtLocation(
                    com.mite.content.MiteWorldGenSpawning.Type.ANIMAL, level, x, y, z, false, resultingY)) continue;
            Wolf wolf = EntityTypes.WOLF.create(level, EntitySpawnReason.EVENT);
            if (wolf == null) continue;
            wolf.snapTo(x + 0.5F, resultingY[0], z + 0.5F, level.getRandom().nextFloat() * 360.0F, 0.0F);
            // rp:217-225 -> on:309-313 -> og:878-908, with perform_light_check=false.
            if (level.getBlockState(wolf.blockPosition().below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                    && level.isUnobstructed(wolf) && level.noBlockCollision(wolf, wolf.getBoundingBox())
                    && level.getEntityCollisions(wolf, wolf.getBoundingBox()).isEmpty()
                    && !level.containsAnyLiquid(wolf.getBoundingBox())) return wolf;
        }
        return null;
    }
}

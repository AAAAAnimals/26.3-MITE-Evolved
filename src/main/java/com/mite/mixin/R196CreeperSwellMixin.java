package com.mite.mixin;

import com.mite.content.MiteW10CreeperCactusState;
import com.mite.content.MiteW10CreeperSwellGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** tf.l_/onEntityDamaged and qs.a/c/d/e; cactus timer is deliberately not persisted. */
@Mixin(Creeper.class)
public abstract class R196CreeperSwellMixin implements MiteW10CreeperCactusState {
    @Unique private int mite$cactusDamageTimer;

    @Override public int mite$cactusDamageTimer() { return mite$cactusDamageTimer; }
    @Override public void mite$onActualCactusDamage(ServerLevel level, BlockPos pos) {
        Creeper self = (Creeper) (Object) this;
        if (com.mite.content.MiteCactusKillCount.get(level, pos) > 1 && self.getRandom().nextInt(2) == 0)
            mite$cactusDamageTimer = 120;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void mite$decrementCactusTimer(CallbackInfo ci) {
        if (mite$cactusDamageTimer > 0) mite$cactusDamageTimer--;
    }

    @Redirect(method = "registerGoals", at = @At(value = "NEW", target = "net/minecraft/world/entity/ai/goal/SwellGoal"))
    private SwellGoal mite$canonicalSwellGoal(Creeper creeper) {
        return new MiteW10CreeperSwellGoal(creeper);
    }

    @Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
    private void mite$noManualIgnition(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        cir.setReturnValue(InteractionResult.PASS);
    }

    @Inject(method = "ignite", at = @At("HEAD"), cancellable = true)
    private void mite$ignoreIgnition(CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "isIgnited", at = @At("HEAD"), cancellable = true)
    private void mite$neverIgnited(CallbackInfoReturnable<Boolean> cir) { cir.setReturnValue(false); }

    @Redirect(method = "addAdditionalSaveData", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/ValueOutput;putBoolean(Ljava/lang/String;Z)V"))
    private void mite$noIgnitedSave(net.minecraft.world.level.storage.ValueOutput output, String key, boolean value) {
        if (!"ignited".equals(key)) output.putBoolean(key, value);
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/Creeper;gameEvent(Lnet/minecraft/core/Holder;)V"))
    private void mite$noExtraPrimeFuseEvent(Creeper self, Holder<GameEvent> event) {
        // tf:88-89 emits only random.fuse at volume 1 and pitch .5.
    }

    /**
     * canonical {@code tf.java:88-89}（{@code if (var1 > 0 && this.bq == 0) this.a("random.fuse", 1.0F, 0.5F);}）：
     * R196 引燃瞬间播放的是 {@code random.fuse}。26.3 {@code Creeper.tick} 的 {@code Creeper.java:135}
     * 播 {@code SoundEvents.CREEPER_PRIMED}（{@code entity.creeper.primed}），与 R196 的
     * {@code assets/.../sound/random/fuse.ogg}（29271B，SHA256 4CF9560E…）**不是同一份字节**，
     * 故不能复用现代事件，改投 {@link com.mite.content.MiteSounds#RANDOM_FUSE}
     * （{@code assets/mite/sounds.json} 的 {@code random.fuse} → {@code mite:imported/random/fuse}）。
     * 音量/音高沿用调用点的 1.0F / 0.5F（= canonical），并保留 {@code Entity.playSound} 的 isSilent 门。
     */
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/monster/Creeper;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V"))
    private void mite$randomFuse(Creeper self, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        if (!self.isSilent()) {
            self.level().playSound(null, self.getX(), self.getY(), self.getZ(),
                    com.mite.content.MiteSounds.RANDOM_FUSE, self.getSoundSource(), volume, pitch);
        }
    }
}

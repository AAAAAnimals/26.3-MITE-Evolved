package com.mite.mixin;

import com.mite.player.MiteXpOwner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** of:257-279: a single award at deathTime20, not each dropAllDeathLoot call. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDropExperienceMixin {
    @Shadow public int deathTime;
    @Shadow protected int lastHurtByPlayerMemoryTime;
    @Unique private Entity mite$xpKiller;
    @Unique private boolean mite$deathXpEmitted;

    @Inject(method="dropExperience",at=@At("HEAD"),cancellable=true)
    private void mite$deferDrop(ServerLevel level, Entity killer, CallbackInfo ci) {
        // Dragon's independent multi-stage death awards are handled by W01DragonDeathXpMixin.
        if ((Object)this instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) return;
        this.mite$xpKiller = killer;
        ci.cancel();
    }

    @Inject(method="tickDeath",at=@At("HEAD"))
    private void mite$immediateDeathTypes(CallbackInfo ci) {
        if ((Object)this instanceof com.mite.content.MiteShadow
            || (Object)this instanceof com.mite.content.MiteFireElemental
            || (Object)this instanceof com.mite.content.MiteNightwing) this.deathTime = 19;
    }

    @Inject(method="tickDeath",at=@At(value="FIELD",
        target="Lnet/minecraft/world/entity/LivingEntity;deathTime:I",opcode=181,shift=At.Shift.AFTER))
    private void mite$dropAtDeathCount(CallbackInfo ci) {
        LivingEntity self=(LivingEntity)(Object)this;
        if (this.deathTime != 20 || this.mite$deathXpEmitted || !(self.level() instanceof ServerLevel level)) return;
        this.mite$deathXpEmitted=true;
        if (!level.getGameRules().get(GameRules.MOB_DROPS) || self.wasExperienceConsumed()
            || !(self instanceof Player || this.lastHurtByPlayerMemoryTime > 0)
            || !self.shouldDropExperience()) return;
        java.util.UUID previous=MiteXpOwner.CURRENT.get();
        try {
            if (self instanceof Player player) MiteXpOwner.CURRENT.set(player.getUUID());
            else MiteXpOwner.CURRENT.remove();
            if (self instanceof Player) {
                com.mite.content.MitePlayerDeathExperience.award(level, self.position().add(0.0,0.5,0.0),
                        self.getExperienceReward(level,this.mite$xpKiller));
            } else {
                ExperienceOrb.award(level, self.position().add(0.0,0.5,0.0), self.getExperienceReward(level,this.mite$xpKiller));
            }
        } finally {
            if (previous == null) MiteXpOwner.CURRENT.remove(); else MiteXpOwner.CURRENT.set(previous);
        }
    }
}

package com.mite.mixin;

import com.mite.content.MiteInfernalCreeper;
import com.mite.content.MiteLooting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** og:251-272 -> tf.s:161-163; tf.a:144-149. No modern loot RNG/extra music discs. */
@Mixin(LivingEntity.class)
public abstract class R196CreeperDropsMixin {
	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196CreeperLoot(ServerLevel level, DamageSource source, boolean playerKilled, CallbackInfo ci) {
		if (!((Object) this instanceof Creeper creeper)) return;
		ci.cancel();
		boolean infernal = creeper instanceof MiteInfernalCreeper;
		int count = creeper.getRandom().nextInt(infernal ? 4 : 3);
		if (infernal && count == 0) count = creeper.getRandom().nextInt(3);
		int fortune = MiteLooting.modifier(source);
		if (fortune > 0) count += creeper.getRandom().nextInt(fortune + 1);
		if (count > 0 && !playerKilled) count -= creeper.getRandom().nextInt(count + 1);
		for (int i = 0; i < count; i++) {
			if (creeper.getLastHurtByPlayerMemoryTime() > 0 || creeper.getRandom().nextInt(3) == 0)
				creeper.spawnAtLocation(level, Items.GUNPOWDER);
		}
	}
	@Inject(method = "dropAllDeathLoot", at = @At("RETURN"))
	private void mite$r196CreeperRecord(ServerLevel level, DamageSource source, CallbackInfo ci) {
		if (!((Object) this instanceof Creeper creeper) || !(source.getEntity() instanceof AbstractSkeleton)) return;
		Item[] records = { Items.MUSIC_DISC_13, Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_BLOCKS,
				Items.MUSIC_DISC_CHIRP, Items.MUSIC_DISC_FAR, Items.MUSIC_DISC_MALL, Items.MUSIC_DISC_MELLOHI,
				Items.MUSIC_DISC_STAL, Items.MUSIC_DISC_STRAD, Items.MUSIC_DISC_WARD, Items.MUSIC_DISC_11, Items.MUSIC_DISC_WAIT };
		creeper.spawnAtLocation(level, records[creeper.getRandom().nextInt(records.length)]);
	}
}

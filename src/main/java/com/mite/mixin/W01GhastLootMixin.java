package com.mite.mixin;

import com.mite.content.MiteAttachments;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** tj.dropFewItems:172-186: two entity-RNG dice, no looting and no modern disc pool. */
@Mixin(LivingEntity.class)
public class W01GhastLootMixin {
	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196GhastLoot(ServerLevel level, DamageSource source, boolean playerKilled, CallbackInfo ci) {
		if (!((Object) this instanceof Ghast ghast)) return;
		ci.cancel();
		if (Boolean.TRUE.equals(ghast.getAttached(MiteAttachments.MASSIVE_FALL_LOOT_DENIED))) return;
		int count = ghast.getRandom().nextInt(2);
		if ("fireball".equals(source.getMsgId()) && source.getEntity() instanceof Player && count < 1) {
			count = 1;
		}
		for (int i = 0; i < count; i++) mite$dropOne(level, ghast, Items.GHAST_TEAR);
		count = ghast.getRandom().nextInt(3);
		for (int i = 0; i < count; i++) mite$dropOne(level, ghast, Items.GUNPOWDER);
	}

	@Unique
	private static void mite$dropOne(ServerLevel level, Ghast ghast, Item item) {
		// nn.b/dropItemStack:1927-1951; ItemEntity initialization is supplied by the existing R196 mixin.
		ItemEntity dropped = ghast.spawnAtLocation(level, new ItemStack(item), ghast.getBbHeight() * 0.5F);
		if (dropped != null && ghast.isOnFire()) dropped.igniteForSeconds(ghast.getRandom().nextInt(7) + 2);
	}
}

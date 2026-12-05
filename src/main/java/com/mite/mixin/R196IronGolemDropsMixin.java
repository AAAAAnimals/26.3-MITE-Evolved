package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 铁傀儡掉落（{@code sd.dropFewItems:185-199}）：
 *
 * <pre>
 * int n = rand.nextInt(3);                                   // aqz.aj subtype 0 = rose
 * drop rose ×n;
 * if (player && !has_taken_massive_fall_damage)              // iron nugget
 *    drop iron_nugget ×(3 + rand.nextInt(3 + looting));
 * </pre>
 *
 * <p>R196 无罂粟掉落（现代默认战利品表已由
 * {@code data/minecraft/loot_table/entities/iron_golem.json} 清空）。仅匹配铁傀儡本身；
 * 土元素与火元素借用现代铁傀儡类，但不继承 R196 铁傀儡的掉落。
 */
@Mixin(Mob.class)
public abstract class R196IronGolemDropsMixin {
	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196IronGolemDrops(ServerLevel level, DamageSource source, boolean killedByPlayer,
			CallbackInfo ci) {
		Object self = this;
		if (self.getClass() != IronGolem.class) return;
		IronGolem golem = (IronGolem) self;
		ci.cancel();
		float dropHeight = golem.getBbHeight() * 0.5F;
		int numFlowers = golem.getRandom().nextInt(3);

		for (int i = 0; i < numFlowers; i++) {
			golem.spawnAtLocation(level, new ItemStack(com.mite.content.MiteBlocks.flower("rose")), dropHeight);
		}

		if (killedByPlayer
				&& !Boolean.TRUE.equals(golem.getAttached(com.mite.content.MiteAttachments.MASSIVE_FALL_DAMAGE))) {
			int looting = com.mite.content.MiteLooting.modifier(source);
			int numNuggets = 3 + golem.getRandom().nextInt(3 + looting);

			for (int i = 0; i < numNuggets; i++) {
				golem.spawnAtLocation(level, new ItemStack(Items.IRON_NUGGET), dropHeight);
			}
		}
	}

	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"), cancellable = true)
	private void mite$r196IronGolemContentsAndEquipment(ServerLevel level, DamageSource source,
			boolean killedByPlayer, CallbackInfo ci) {
		Object self = this;
		if (self.getClass() != IronGolem.class) return;
		IronGolem golem = (IronGolem) self;
		ci.cancel();
		com.mite.content.MiteArrowRecovery.dropContainedItems(golem, level);
		com.mite.content.MiteEquipmentDrops.drop(level, golem, source, killedByPlayer);
	}
}
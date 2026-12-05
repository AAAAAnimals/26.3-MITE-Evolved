package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MOB-AUDIT（2026-10-29，动物/飞行链 P1-5）：鱿鱼墨囊只在「玩家击杀」时掉落，且固定 1 个。
 *
 * <pre>
 * canonical sc.java:60-65
 *   protected void dropFewItems(boolean recently_hit_by_player, nb damage_source) {
 *      if (recently_hit_by_player) this.dropItemStack(new ye(yc.aY, 1, 0), 0.0F);   // 墨囊 ×1
 *   }
 * </pre>
 *
 * <p>现代鱿鱼走战利品表（非玩家击杀也掉、数量 1..3）⇒ 这里接管：非玩家击杀不掉，玩家击杀固定掉 1。
 * 现代战利品表由 {@code data/minecraft/loot_table/entities/squid.json} 清空。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Mob.class)
public abstract class R196SquidInkMixin {

	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"), cancellable = true)
	private void mite$r196SquidInk(ServerLevel level, DamageSource source, boolean killedByPlayer,
			CallbackInfo ci) {
		if (!((Object) this instanceof Squid squid)) {
			return;
		}

		ci.cancel();

		if (killedByPlayer) { // sc.java:62
			squid.spawnAtLocation(level, new ItemStack(Items.INK_SAC, 1)); // sc.java:63（固定 1 个）
		}
	}
}

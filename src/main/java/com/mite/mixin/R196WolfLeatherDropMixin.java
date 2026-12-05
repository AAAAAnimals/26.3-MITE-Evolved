package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MOB-AUDIT（2026-10-29，动物链 P1-1）：狼「必掉 1 皮革」。
 *
 * <pre>
 * canonical sf.java:156-159
 *   protected void dropFewItems(boolean recently_hit_by_player, nb damage_source) {
 *      this.b(yc.aH.cv, 1);     // 皮革 ×1，无随机、不看是否玩家击杀
 *   }
 * </pre>
 *
 * <p><b>注入点</b>：现代掉落分两条路——{@code LivingEntity.die:1518} 先 {@code dropFromLootTable}（战利品表），
 * 再 {@code dropCustomDeathLoot}（自定义）。只挂后者会与战利品表叠加（实机复测：狼掉 2 皮革）。
 * 因此改挂 {@code Mob.dropFromLootTable} HEAD 并取消，直接给 1 皮革。
 *
 * <p><b>已实机验证</b>：2026-10-29 22:5x，玩家击杀狼 → 掉落恰好 1 皮革。
 */
@Mixin(Mob.class)
public abstract class R196WolfLeatherDropMixin {

	@Inject(method = "dropFromLootTable", at = @At("HEAD"), cancellable = true)
	private void mite$r196WolfLeather(ServerLevel level, DamageSource source, boolean playerKilled,
			CallbackInfo ci) {
		if (!((Object) this instanceof Wolf wolf)) {
			return;
		}
		// EntityHellhound.dropFewItems is empty; do not apply inherited sf leather to that species.
		if (wolf instanceof com.mite.content.MiteHellhound) {ci.cancel();return;}

		wolf.spawnAtLocation(level, new ItemStack(Items.LEATHER, 1)); // sf.java:158
		ci.cancel();
	}
}

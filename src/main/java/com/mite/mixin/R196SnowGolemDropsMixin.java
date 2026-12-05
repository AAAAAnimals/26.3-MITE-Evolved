package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MOB-AUDIT（2026-10-29，元素/傀儡链 P2-3）：雪傀儡掉落按 R196 结算。
 *
 * <pre>
 * canonical sb.java:72-79
 *   protected void dropFewItems(boolean recently_hit_by_player, nb damage_source) {
 *      int n = this.ab.nextInt(8 + damage_source.getLootingModifier() * 4);
 *      for (int i = 0; i < n; i++) this.b(yc.aF.cv, 1);   // 雪球
 *   }
 * </pre>
 *
 * <p>现代 {@code SnowGolem} 走战利品表 {@code entities/snow_golem}（0..15 个雪球、且受抢夺附魔按不同公式加成），
 * 与 canonical 的 {@code nextInt(8 + looting*4)} 分布不同 ⇒ 此处接管并清空现代表（见
 * {@code data/minecraft/loot_table/entities/snow_golem.json}）。
 *
 * <p><b>注意</b>：canonical 不看「是否玩家击杀」，只看抢夺等级（掉落数 = {@code nextInt(8+4*looting)}，
 * 含 0），故这里不判 {@code killedByPlayer}。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(LivingEntity.class)
public abstract class R196SnowGolemDropsMixin {

	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196SnowGolemDrops(ServerLevel level, DamageSource source, boolean killedByPlayer,
			CallbackInfo ci) {
		if (!((Object) this instanceof SnowGolem golem)) {
			return;
		}

		ci.cancel();

		// sb.java:74：掉落数 = nextInt(8 + looting*4)
		int looting = com.mite.content.MiteLooting.modifier(source);
		int numDrops = golem.getRandom().nextInt(8 + looting * 4);

		for (int i = 0; i < numDrops; i++) {
			golem.spawnAtLocation(level, new ItemStack(Items.SNOWBALL));
		}
	}
}

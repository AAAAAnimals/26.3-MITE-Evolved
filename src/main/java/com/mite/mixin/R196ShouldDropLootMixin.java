package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 掉落总门（NF-005）。
 *
 * <p>canonical {@code of.java:886-889}：
 * <pre>
 * if (!this.g_() &amp;&amp; this.q.O().b("doMobLoot")) {
 *    if (!this.has_taken_massive_fall_damage || this.ab.nextFloat() &lt; 0.1F) {
 *       this.dropFewItems(this.aT &gt; 0, par1DamageSource);
 *    }
 *    this.dropContainedItems();
 *    this.a(this.aT &gt; 0, var4);
 * }
 * </pre>
 * 其中 {@code g_()} 的三个定义：{@code of.java:253}（基类，恒 {@code false}）、
 * {@code nk.java:93}（{@code return this.b() < 0}，即<b>只有 nk 血统</b>才用「幼年」当门）、
 * {@code tw.java:58}（僵尸，恒 {@code false}，故幼年僵尸照常掉落）。
 *
 * <p>{@code nk extends on} 在 canonical 里只有两个子类：{@code rp}（家畜/动物族）与 {@code ub}（村民）。
 * 现代宿主 {@code LivingEntity.java:587-589} 是 {@code !this.isBaby() &amp;&amp; MOB_DROPS} —— 把 nk 的
 * 幼年门<strong>全局化</strong>了，导致幼年僵尸/幼年猪人/幼年岩浆怪等本应掉落的生物被整体跳过。
 * 本 mixin 把门收回成「基类恒真 + 仅 nk 血统看幼年」，nk 血统在端口用 {@code Animal}（家畜族）与
 * {@code AbstractVillager}（村民）代理 —— 这两者恰好是 R196 中唯二有年龄位且会成年的掉落主体。
 *
 * <p>注意：本注入只替换门；{@code dropFromLootTable}/{@code dropCustomDeathLoot} 的调用次序
 * （{@code LivingEntity.java:1517-1519}）与各组生物自己的战利品 mixin 不动。
 */
@Mixin(LivingEntity.class)
public abstract class R196ShouldDropLootMixin {

	@Inject(method = "shouldDropLoot", at = @At("HEAD"), cancellable = true)
	private void mite$r196ShouldDropLoot(final ServerLevel level, final CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		boolean doMobLoot = level.getGameRules().get(GameRules.MOB_DROPS);
		// canonical nk.java:93：只有 nk 血统（家畜 rp / 村民 ub）以「幼年」为门。
		boolean nkFamily = self instanceof Animal || self instanceof AbstractVillager;
		if (nkFamily && self.isBaby()) {
			cir.setReturnValue(false);
			return;
		}
		cir.setReturnValue(doMobLoot);
	}
}

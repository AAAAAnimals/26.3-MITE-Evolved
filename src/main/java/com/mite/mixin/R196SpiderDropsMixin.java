package com.mite.mixin;

import com.mite.content.MiteAttachments;
import com.mite.content.MiteSpiderWebs;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 蛛形纲掉落（{@code EntityArachnid.dropFewItems:187-201}）。
 *
 * <pre>
 * if (recently_hit_by_player) {
 *     while (this.num_webs-- &gt; 0) this.dropItemStack(new ye(yc.M.cv));   // yc.M = 线（id 31 string）
 * }
 * if (recently_hit_by_player
 *         &amp;&amp; (this.ab.nextInt(3) == 0 || this.ab.nextInt(1 + damage_source.getButcheringModifier()) &gt; 0)) {
 *     this.b(yc.bw.cv, 1);                                             // yc.bw = 蜘蛛眼（id 119 spiderEye）
 * }
 * </pre>
 *
 * <p>现代默认掉落表（原版 {@code entities/spider}、{@code entities/cave_spider}，以及端口
 * {@code mite:entities/wood_spider}、{@code demon_spider}、{@code black_widow}）已置空，
 * 由本 mixin 统一按 R196 规则掉落。
 *
 * <p><b>登记（未完成）</b>：R196 的 {@code recently_hit_by_player} 以现代 {@code killedByPlayer} 近似。
 */
@Mixin(net.minecraft.world.entity.Mob.class) // 26.3: dropCustomDeathLoot 声明于 Mob
public class R196SpiderDropsMixin {
	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"))
	private void mite$r196ArachnidDrops(ServerLevel level, DamageSource source, boolean killedByPlayer,
			CallbackInfo ci) {
		if (!killedByPlayer) {
			return;
		}

		if (!((Object) this instanceof Spider self)) { return; }
		if (Boolean.TRUE.equals(self.getAttached(MiteAttachments.MASSIVE_FALL_LOOT_DENIED))) {
			return;
		}
		int numWebs = self.getAttachedOrCreate(MiteAttachments.NUM_WEBS,
				() -> MiteSpiderWebs.initialWebs(self));

		while (numWebs-- > 0) {
			self.spawnAtLocation(level, new ItemStack(Items.STRING));
		}

		// EntityArachnid:196：`nextInt(3)==0 || nextInt(1 + butchering) > 0`（屠宰附魔加成；0 时 nextInt(1) 恒 0）。
		if (self.getRandom().nextInt(3) == 0
				|| self.getRandom().nextInt(1 + com.mite.content.MiteButchering.modifier(source)) > 0) {
			self.spawnAtLocation(level, new ItemStack(Items.SPIDER_EYE));
		}
	}
}

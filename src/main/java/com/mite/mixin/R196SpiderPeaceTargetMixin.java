package com.mite.mixin;

import com.mite.content.MiteDemonSpider;
import com.mite.content.MiteWoodSpider;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code EntityArachnid.findPlayerToAttack():145-147} 的目标门。
 *
 * <p><b>26.3 适配（2026-10-25）</b>：{@code setTarget} 声明于 {@code Mob:252}，而 Mixin 的 {@code method=}
 * 不解析父类 —— 原先挂在 {@code @Mixin(Spider.class)} 上的同名注入带 {@code require = 0}，实测**空转**，
 * 于是「白天和平的蛛形纲不会主动把玩家设为目标」这一条从未生效（只剩 {@code R196SpiderPeaceMixin} 的
 * 每 tick 1% 清目标兜底）。本 mixin 改挂 {@code Mob} 并以 {@code instanceof Spider} 限定，逻辑与原实现一致。
 *
 * <p>canonical：{@code peacefulDuringDay() && d(1.0F) > 0.5F && isOutdoors()} ⇒ 返回 {@code null}（不选玩家）；
 * {@code d(1.0F)} 是**所在位置亮度**（{@code nn:1477-1493}），{@code isOutdoors()} 以 {@code canSeeSky} 近似，
 * 并保留「最近被该玩家伤害则仍可反击」的例外。
 *
 * <p><b>MOB-AUDIT 修复（2026-10-29，spider 链 P0-1）</b>：旧代码把亮度误读为 {@code health/maxHealth}，
 * 白天「不主动锁定玩家」几乎永不生效。
 */
@Mixin(Mob.class)
public abstract class R196SpiderPeaceTargetMixin {

	@Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
	private void mite$spiderPeacefulTargetGate(LivingEntity target, CallbackInfo ci) {
		if (!(((Object) this) instanceof Spider self) || true) {
			// AI-A10：白天门已移入 MiteArachnidLegacyAiGoal#findPlayerToAttack（EntityArachnid:144-146 用 isOutdoors，且受击报复 tm:29 不经此门），本注入停用。
			return;
		}

		if (!(target instanceof Player)) {
			return;
		}

		// EntityArachnid.peacefulDuringDay():139-141 基类 true；木蜘蛛/恶魔蜘蛛/洞穴蜘蛛 false。
		boolean peaceful = !(self instanceof MiteWoodSpider) && !(self instanceof MiteDemonSpider)
				&& !(self instanceof net.minecraft.world.entity.monster.spider.CaveSpider);

		if (peaceful && self.getLightLevelDependentMagicValue() > 0.5F
				&& self.level().canSeeSky(self.blockPosition())
				&& self.getLastHurtByMob() != target) {
			ci.cancel();
		}
	}
}
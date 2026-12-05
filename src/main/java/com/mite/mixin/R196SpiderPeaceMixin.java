package com.mite.mixin;

import com.mite.content.MiteDemonSpider;
import com.mite.content.MiteWoodSpider;

import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 蛛形纲（{@code EntityArachnid}）的「白天和平」行为。
 *
 * <ul>
 *   <li>{@code EntityArachnid.peacefulDuringDay():139-141} 基类返回 {@code true}；
 *       {@code EntityWoodSpider.peacefulDuringDay():30-32} 返回 {@code false}（木蜘蛛族白天也主动攻击）；</li>
 *   <li>{@code EntityArachnid.findPlayerToAttack:145-147}：
 *       {@code peacefulDuringDay() && d(1.0F) > 0.5F && isOutdoors() ? null : super.findPlayerToAttack(...)}；</li>
 *   <li>{@code EntityArachnid.checkSwitchingToPeaceful:36-49}（由 {@code l_()} 每 tick 调用，仅服务端）：
 *       {@code bN() instanceof uf && peacefulDuringDay() && d(1.0F) > 0.5F
 *       && !(getLastHarmingEntity() instanceof uf) && ab.nextInt(100) == 0 && isOutdoors()}
 *       → {@code setEntityToAttack(null)}。</li>
 * </ul>
 *
 * <p><b>登记（未完成）</b>：R196 {@code isOutdoors()}（{@code abw.isOutdoors:5561} 的 7×7 天顶检查）
 * 以现代 {@code level.canSeeSky(pos)} 近似；{@code findPlayerToAttack} 的「不选玩家」以
 * {@code Mob.setTarget} 门近似，并加入 {@code getLastHurtByMob() != target} 例外以保留 R196 的
 * 报复（反击）路径；{@code d(1.0F)} 以 {@code health / maxHealth} 近似。
 */
@Mixin(Spider.class)
public class R196SpiderPeaceMixin implements com.mite.content.MiteArachnidAi {

	/** R196 {@code EntityArachnid.peacefulDuringDay():139-141}（木蜘蛛族 {@code EntityWoodSpider:30-32}、
	 * 恶魔蜘蛛 {@code EntityDemonSpider:30-32}、洞穴蜘蛛 {@code te:14-17} 均为 {@code false}）。 */
	@Unique
	private boolean mite$peacefulDuringDay(Spider self) {
		return !(self instanceof MiteWoodSpider) && !(self instanceof MiteDemonSpider)
				&& !(self instanceof net.minecraft.world.entity.monster.spider.CaveSpider);
	}


	@Unique
	private com.mite.content.MiteArachnidLegacyAiGoal mite$legacyAi;

	@Override
	public com.mite.content.MiteArachnidLegacyAiGoal mite$arachnidAi() {
		return this.mite$legacyAi;
	}

	/**
	 * AI-A01..A09：R196 {@code of.java:2077-2087} {@code bf()?bi():bl()}，{@code og.bf():677}=false ⇒ 蛛形纲只跑
	 * {@code on.bl():28-254}，不跑任何 AI task。清空 Spider:57-68 的 Float/AvoidEntity(Armadillo)/LeapAtTarget/
	 * SpiderAttackGoal/WaterAvoidingRandomStroll/LookAtPlayer/RandomLookAround 与 HurtBy/SpiderTargetGoal(Player,IronGolem)，
	 * 以 {@link com.mite.content.MiteArachnidLegacyAiGoal} 承接整条旧链（含鸡猎物 {@code EntityArachnid:149-158}）。
	 */
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$installLegacyAi(CallbackInfo ci) {
		Spider self = (Spider) (Object) this;
		self.getGoalSelector().removeAllGoals(goal -> true);
		((MobGoalSelectorAccessor) (Object) this).mite$targetSelector().removeAllGoals(goal -> true);
		this.mite$legacyAi = new com.mite.content.MiteArachnidLegacyAiGoal(self);
		self.getGoalSelector().addGoal(0, this.mite$legacyAi);
	}

	/**
	 * R196 {@code findNonPlayerToAttack:148-153} 门：白天和平且**所在位置亮度 > 0.5**
	 * （{@code d(1.0F)}，见 {@code nn:1477-1493}）且露天 → 不捕猎。
	 *
	 * <p><b>MOB-AUDIT 修复（2026-10-29，spider 链 P0-1）</b>：旧代码把 {@code d(1.0F)} 误读成
	 * 「生命 > 50%」，导致白天变温和的门几乎永不成立。
	 */
	@Unique
	private boolean mite$canHuntPrey(Spider self) {
		return !(this.mite$peacefulDuringDay(self)
				&& com.mite.content.W07R196Light.entityBrightness(self) > 0.5F
				&& com.mite.content.MiteOutdoors.isOutdoors(self.level(), self.blockPosition()));
	}

	/** R196 {@code EntityArachnid.checkSwitchingToPeaceful:36-49}（{@code l_()} 每 tick）。 */
	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$switchToPeaceful(CallbackInfo ci) {
		Spider self = (Spider) (Object) this;

		if (self.level().isClientSide() || !this.mite$peacefulDuringDay(self)) {
			return;
		}

		if (self.getTarget() instanceof Player
				&& com.mite.content.W07R196Light.entityBrightness(self) > 0.5F
				&& !(self.getLastHurtByMob() instanceof Player)
				&& self.getRandom().nextInt(100) == 0
				&& com.mite.content.MiteOutdoors.isOutdoors(self.level(), self.blockPosition())) {
			self.setTarget(null);
		}
	}
}

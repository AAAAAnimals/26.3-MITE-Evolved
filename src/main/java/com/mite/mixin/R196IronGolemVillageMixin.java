package com.mite.mixin;

import com.mite.content.MiteGolemVillageAccess;
import com.mite.content.MiteIronGolemVillageTargetGoal;
import com.mite.content.MiteVillageData;
import com.mite.content.MiteVillageManager;
import com.mite.content.MiteVillageRuntime;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.golem.IronGolem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 铁傀儡的**村庄缓存** + **目标 goal 注册**（O-293，canonical {@code sd.bk():35-49}、{@code sd:19}）。
 *
 * <pre>
 * sd:19      this.d.a(1, new qw(this));                       // target selector 优先位 1
 * sd:35-49   protected void bk() {
 *               if (--this.bq &lt;= 0) {
 *                  this.bq = 70 + this.ab.nextInt(50);        // ← 刷新间隔（RNG）
 *                  this.bp = this.q.A.a(x, y, z, 32);         // ← 32 格内最近村庄（缓存）
 *                  …
 *               }
 *               super.bk();
 *            }
 * </pre>
 *
 * <p><b>RNG</b>：{@code nextInt(50)} 每次刷新抽 1 次（服务端；客户端不抽）。刷新节拍 = 傀儡自身 tick
 * （注入 {@code IronGolem.aiStep} TAIL，服务端门），与 canonical {@code bk()}（每 tick 调用、内部计数）一致。
 *
 * <p><b>登记</b>：canonical {@code bq} 的初值是 0（构造默认）⇒ 首个 tick 立即刷新；本类同样从 0 开始。现代
 * {@code IronGolem} 无 {@code bT()} 访问器 ⇒ 用 {@link MiteGolemVillageAccess} 由本 mixin 实现、供目标 goal 读取。
 */
@Mixin(IronGolem.class)
public abstract class R196IronGolemVillageMixin implements MiteGolemVillageAccess {
	/** canonical {@code sd:3 rj bp}：缓存的村庄。 */
	@Unique
	private MiteVillageRuntime mite$village;

	/** canonical {@code sd:2 private int bq}：刷新倒计时。 */
	@Unique
	private int mite$villageRefreshTimer;

	/** sd.getExperienceValue:238-239 = inherited 5 * 4. */
	@Inject(method = "<init>", at = @At("TAIL"))
	private void mite$r196GolemExperience(net.minecraft.world.entity.EntityType<? extends IronGolem> type,
			net.minecraft.world.level.Level level, CallbackInfo ci) {
		if (net.minecraft.resources.Identifier.withDefaultNamespace("iron_golem")
				.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type))) {
			((MobXpRewardAccessor) this).mite$setXpReward(20);
		}
	}

	private static boolean mite$isR196VillageGolem(IronGolem golem) {
		return net.minecraft.resources.Identifier.withDefaultNamespace("iron_golem")
				.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(golem.getType()));
	}

	/** canonical {@code sd.bk():36-46}。 */
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void mite$r196RefreshVillageCache(CallbackInfo ci) {
		IronGolem self = (IronGolem) (Object) this;
		if (!mite$isR196VillageGolem(self)) return;

		if (!(self.level() instanceof ServerLevel level)) {
			return;   // 客户端不跑村庄逻辑、不抽 RNG
		}

		if (--this.mite$villageRefreshTimer > 0) {
			return;
		}

		this.mite$villageRefreshTimer = 70 + self.getRandom().nextInt(50);   // sd:38

		MiteVillageManager manager = MiteVillageData.get(level).manager();

		this.mite$village = manager.nearestVillage(self.blockPosition().getX(), self.blockPosition().getY(),
				self.blockPosition().getZ(), 32);   // sd:39（32 格）
		if (this.mite$village == null) {
			self.clearHome();
		} else {
			self.setHomeTo(new net.minecraft.core.BlockPos(this.mite$village.centerX(), this.mite$village.centerY(),
					this.mite$village.centerZ()), (int) (this.mite$village.radius() * 0.6F));
		}
	}

	/** canonical {@code sd.bT()}：只读缓存，不重新找村。 */
	@Override
	public MiteVillageRuntime mite$village() {
		return this.mite$village;
	}

	/** canonical {@code sd:19 this.d.a(1, new qw(this))}。 */
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196VillageTargetGoal(CallbackInfo ci) {
		IronGolem self = (IronGolem) (Object) this;
		if (!mite$isR196VillageGolem(self)) return;
		com.mite.content.W05R196GolemGoals.install(self, ((MobGoalSelectorAccessor) self).mite$goalSelector());
		var targets = ((MobGoalSelectorAccessor) self).mite$targetSelector();
		targets.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.target.DefendVillageTargetGoal);
		targets.addGoal(1, new MiteIronGolemVillageTargetGoal(self));
	}
}

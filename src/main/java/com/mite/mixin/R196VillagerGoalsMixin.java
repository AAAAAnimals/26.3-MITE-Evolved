package com.mite.mixin;

import com.mite.content.MiteAvoidPotentialPredatorsGoal;
import com.mite.content.MiteEnterDoorGoal;
import com.mite.content.MiteMoveIndoorsGoal;
import com.mite.content.MiteSeekShelterFromRainGoal;
import com.mite.content.MiteVillagerDoorBreedGoal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.npc.villager.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村民 AI 注册（canonical {@code ub.java:32-48} 的 {@code this.c.a(...)} 列表，与 {@code EntityLivestock}
 * 的注册同型）。本 mixin 只补**可忠实建模**的条目：
 *
 * <pre>
 * ub.:36  this.c.a(2, new qb(this, 0.6F));                  // 夜间/下雨走到分配的门（→ MiteMoveIndoorsGoal，优先级 2）
 * ub.:37  this.c.a(3, new qo(this));                        // 门旁：切导航 avoid 标志 + ri.e()（→ MiteEnterDoorGoal，**最小等价**）
 * ub.:40  this.c.a(6, new pz(this));                        // 门驱动繁殖（→ MiteVillagerDoorBreedGoal，优先级 6）
 * ub.:48  this.c.a(2, new EntityAIAvoidPotentialPredators(this, 0.6F, true)); // → {@link MiteAvoidPotentialPredatorsGoal}
 * ub.:47  this.c.a(4, new EntityAISeekShelterFromRain(this, 0.6F, true));     // → {@link MiteSeekShelterFromRainGoal}
 * </pre>
 *
 * <p>B13（2026-10-30）：{@code ub.:47-48} 两条 MITE 专有目标此前从未给村民注册，现已按 canonical 的
 * 优先级（4 / 2）与速度（{@code 0.6F}）登记；两个目标类对 task_owner 只要求通用 {@code og}
 * （{@code EntityAISeekShelterFromRain.java:4-6}、{@code EntityAIAvoidPotentialPredators.java:9-11}），
 * 故 {@code Animal} 专属假设已移除（马 {@code isShy} 分支 {@code :29-35} 仍是可选分支）。
 *
 * <p><b>最小等价（已接线）</b>：{@code qo}（{@code ub.:37}，优先级 3）由 {@link MiteEnterDoorGoal} 承接。canonical 依赖的
 * R196 {@code PathNavigate.b(false)/c(false)}（{@code setAvoidWater(false)}/{@code setAvoidSun(false)}）在 26.3
 * {@code PathNavigation} 无对应 API（仅 {@code setCanFloat}/{@code setCanOpenDoors}，{@code javap} 实证），
 * 且其 {@code ri.e()} 计数器（{@code ri.f()} 的消费者未定位）在本端口无建模 ⇒ 该目标只保留「门旁判定 + 走门」的可建模部分，
 * 差异登记见 {@link MiteEnterDoorGoal} 类注释。
 *
 * <p>{@code ub.:33-35/38-46} 的其余目标（{@code pp}={@code EntityAISwimming}、{@code pg} 躲避、
 * {@code qv} 看玩家、{@code py} 看实体、{@code qi}/{@code qd}/{@code pz}/{@code qt}/{@code qk}/{@code pv}×2/
 * {@code qm}/{@code px}）在现代由 brain 语义覆盖，不在本项范围。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Mob.class)
public abstract class R196VillagerGoalsMixin {
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("RETURN"))
	private void mite$registerVillagerGoals(CallbackInfo ci) {
		Mob mob = (Mob) (Object) this;

		if (!(mob.level() instanceof ServerLevel)) {
			return;
		}

		if (!(mob instanceof Villager) || !(mob instanceof PathfinderMob pathfinder)) {
			return;
		}

		var selector = ((MobGoalSelectorAccessor) pathfinder).mite$goalSelector();
		// ub:30-31 -> rf.b/a: closed wooden doors allowed; avoid water from construction onward.
		var navigation = com.mite.content.MiteNavigatorFlags.of(pathfinder).install();
		navigation.setCanPathThroughClosedWoodenDoors(true);
		navigation.setAvoidsWater(true);
		selector.addGoal(2, new MiteMoveIndoorsGoal(pathfinder));
		// O-146 / 11-02：canonical ub:37 `this.c.a(3, new qo(this))` —— 类注释里那条「未接 qo」登记**已由本行落实**。
		// 最小等价与差异（门判据退化为门方块 / avoidSun 无对应 / ri.e() 无承载 / 不设移动）见 MiteEnterDoorGoal 的类注释。
		selector.addGoal(3, new MiteEnterDoorGoal(pathfinder));
		// canonical ub.java:48 `this.c.a(2, new EntityAIAvoidPotentialPredators(this, 0.6F, true));`
		// MITE 专有目标（26.3 无对应）：1/10 概率评估，最近捕食者距离² < 32²/4=256 时逃离；速度 0.6F。
		selector.addGoal(2, new MiteAvoidPotentialPredatorsGoal(pathfinder, 0.6F));
		// canonical ub.java:47 `this.c.a(4, new EntityAISeekShelterFromRain(this, 0.6F, true));`
		// MITE 专有目标：RNG.chance_in_16 命中且身在雨中 → 找 16 格内不淋雨的落脚点；速度 0.6F。
		selector.addGoal(4, new MiteSeekShelterFromRainGoal(pathfinder, 0.6F));
		// canonical ub.java:40 `this.c.a(6, new pz(this));` —— 门驱动的村民繁殖（1/500、300 刻、门数×0.35）。
		// 2026-10-29 W11-24：原注册在优先级 3 且注释误引 ub:38（那是 qi，优先级 4）；canonical 是第 40 行、优先级 6
		// （門目标 qo 在 3 ⇒ 门行为优先于繁殖）。优先级影响与 qo 同优先级时的可替换关系，故按 canonical 改 6。
		if (mob instanceof Villager villager) {
			selector.addGoal(6, new MiteVillagerDoorBreedGoal(villager));
		}
	}
}

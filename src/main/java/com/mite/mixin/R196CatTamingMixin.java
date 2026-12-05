package com.mite.mixin;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 山猫/猫 {@code rx} 的驯服与经验。
 *
 * <ul>
 *   <li>{@code rx.getExperienceValue}（未覆写）→ 基类 {@code of:2521} = 5。</li>
 *   <li>{@code rx.dropFewItems:123-125} = **空**（无掉落；现代猫掉线 → 端口以空战利品表覆盖）。</li>
 *   <li>{@code rx.onEntityRightClicked:148-167}：未驯服 + {@code isFoodItem}（{@code yc.aW}/鱼）+ 距离 &lt; 3
 *       且 {@code taming_cooldown == 0} 时尝试驯服（{@code getTamingOutcome:128-131} = {@code nextInt(3)==0 ? 1 : 0}，
 *       即 1/3）；**失败 → {@code taming_cooldown = 400}**（{@code oq:248-249} 每 tick 递减）。</li>
 * </ul>
 *
 * <p><b>O-140 已落</b>：① {@code isFoodItem}（{@code rx:187-194}）改为**逐物品判据** —— 仅
 * {@code yc.aW}（{@code fishRaw} = 现代 {@code minecraft:cod}）与 {@code yc.fishLargeRaw}
 * （{@code fish_salmon_raw} = 现代 {@code minecraft:salmon}），**生鱼**；熟鱼不是猫食（{@code yc.fishLargeCooked}
 * 是另一个物品）⇒ 取代现代 CAT_FOOD / OCELOT_FOOD 物品标签（该标签还含熟鱼）；
 * ② {@code rx:148} 的第一道门 {@code this.bq.f()} 已接（见 {@link #mite$isTemptedBySalmon}）。</p>
 *
 * <p><b>2026-10-25 修复（PORT-CAT-TYPE-RNG-O1）</b>：③ {@code rx:156-161} 驯服成功时 R196 抽
 * {@code nextInt(3)} 并 {@code p(1 + nextInt(3))} 设 CatType（{@code bhg.java:26-36}：1=black / 2=red /
 * 3=siamese）⇒ 已在 {@code Ocelot.setTrusting(true)} 之后补做这次抽取，并把 ocelot 转换为等花色的
 * 已驯服 {@code Cat}（见 {@link #mite$convertTrustedOcelot}）；④ {@code bq.f()} 为实现**最小等价**
 * （tempt 任务的运行态在端口无公开访问点）⇒ 见 {@link #mite$isTemptedBySalmon} 的边界说明。</p>
 * <p><b>2026-10-25 上机修复（P0）</b>：本类原为 {@code @Mixin({Cat.class, Ocelot.class})}，含一处
 * {@code @At(INVOKE, target = ".../Ocelot;setTrusting(Z)V")} 的转化注入。26.3 的
 * {@code Cat extends TamableAnimal} / {@code Ocelot extends Animal} **互不继承**，而
 * {@code Cat.mobInteract}（{@code Cat.java:408}）不调用 {@code Ocelot.setTrusting} ⇒ 该注入在 {@code Cat}
 * 分支 0 命中、{@code Cat} 类一加载即崩。现拆为：本类只挂 {@link Cat}，通用注入（经验/冷却门）；
 * 花色抽取与 {@code setTrusting} 后的转化移到 {@link R196OcelotTamingMixin}（只挂 {@code Ocelot}）。
 */
@Mixin(Cat.class)
public abstract class R196CatTamingMixin {
	@Unique
	private int mite$tamingCooldown;

	@Unique
	private int mite$lastCooldownTick;

	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("TAIL"))
	private void mite$r196CatXp(CallbackInfo ci) {
		((com.mite.mixin.MobXpRewardAccessor) (Object) this).mite$setXpReward(5); // R196 of:2521 base 5
	}

	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void mite$gateTamingAttempt(Player player, net.minecraft.world.InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		Mob self = (Mob) (Object) this;
		ItemStack stack = player.getItemInHand(hand);
		this.mite$decayCooldown(self);

		if (!mite$isFood(self, stack) || !mite$isUntamed(self)) {
			return;
		}

		// R196 rx:148 = `this.bq.f() && this.isFoodItem(item_stack) && player.e(this) < 9.0`：
		// 门不过就不驯服（也不消耗物品），落到 canonical 的 super.onEntityRightClicked 分支。
		if (!mite$isTemptedBySalmon(self, stack, player) || player.distanceToSqr(self) >= 9.0) {
			cir.setReturnValue(InteractionResult.SUCCESS);
			return;
		}

		if (this.mite$tamingCooldown > 0) {
			// R196：冷却中不尝试驯服、也不消耗物品
			cir.setReturnValue(InteractionResult.SUCCESS);
		}
	}

	/** 以 {@code tickCount} 差惰性递减冷却（避免向 {@code Ocelot} 未声明的 {@code tick} 注入）。 */
	@Unique
	private void mite$decayCooldown(Mob self) {
		int now = self.tickCount;
		int elapsed = now - this.mite$lastCooldownTick;

		if (elapsed > 0) {
			this.mite$tamingCooldown = Math.max(0, this.mite$tamingCooldown - elapsed);
			this.mite$lastCooldownTick = now;
		}
	}

	@Inject(method = "mobInteract", at = @At("RETURN"))
	private void mite$applyTamingCooldown(Player player, net.minecraft.world.InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		Mob self = (Mob) (Object) this;
		ItemStack stack = player.getItemInHand(hand);

		// r196 rx:156-162：成功 → j(true) / p(1 + nextInt(3)) / b(owner) / i(true)，
		// **只有失败**才 taming_cooldown = 400（rx:154）。成功那一支已由
		// {@link #mite$convertTrustedOcelot} 在 setTrusting(true) 后立刻吞掉，不会走到这里置冷却。
		if (mite$isFood(self, stack) && mite$isUntamed(self) && mite$isTemptedBySalmon(self, stack, player)) {
			this.mite$tamingCooldown = 400; // R196 rx:154 驯服失败
		}
	}

	@Unique
	private static boolean mite$isUntamed(Mob self) {
		if (self instanceof net.minecraft.world.entity.TamableAnimal tamable) {
			return !tamable.isTame();
		}

		return true; // Ocelot 非 TamableAnimal（现代山猫是独立的 isTrusting 状态）
	}

	@Unique
	private static boolean mite$isFood(Mob self, ItemStack stack) {
		// R196 rx.isFoodItem:187-194 -- `item_stack.b() instanceof xx`（ItemFood）且恰为 yc.aW / yc.fishLargeRaw。
		//   yc.aW          = ItemMeat(93, "fishRaw", vanilla texture fish_raw) -> minecraft:cod（MITE 保留）
		//   yc.fishLargeRaw = ItemMeat(973, "fish_salmon_raw")（yc.java:499）   -> mite:fish_large_raw
		// **O-184(rx) 修正**：旧写成原版生马哈鱼物品（`minecraft:salmon`，见下），而该物品已被 MITE 物理移除
		// 且 id 973 当时无端口物品 ⇒ 第二项永不可达；现注册 mite:fish_large_raw（MiteFoods，贴图取 R196 原包
		// fish_salmon_raw.png）并改指它。
		// 熟鱼不是猫食（yc.fishLargeCooked 是另一个物品）。
		return stack.is(net.minecraft.world.item.Items.COD)
				|| stack.is(com.mite.content.MiteFoods.FISH_LARGE_RAW);
	}

	/**
	 * R196 {@code rx:148} 的第一道门 {@code this.bq.f()}。{@code bq} 是**第二个** tempt 任务
	 * （{@code rx:11 this.bq = new qu(this, 0.6, yc.fishLargeRaw.cv, true)}）⇒ 它只反映**生鲑鱼**那条 tempt
	 * 任务是否正在运行（{@code qu:123-125 f() = j}，{@code j} 在 {@code qu.c():99} 置 true）。
	 *
	 * <p>**最小等价**：canonical {@code qu.a():41-46} —— 存在**可见**且距离 ≤ 10.0（{@code if (!(distance > 10.0))}）
	 * 的玩家手持该 tempt 物品（{@code held_item_stack.d == this.k}）。</p>
	 *
	 * <p>**登记（边界）**：canonical 另含 tempt 任务自身的 {@code i} 冷却（{@code qu.a():26-29}）、
	 * {@code b()} 的重瞄/漂移规则（{@code qu.b():70-92}）与「当前 tempt 目标 == 该玩家」的判定（{@code qu.a():46-48}
	 * 的 {@code distance -= 4.0}）；端口无 tempt 任务的公开运行态，故未复刻。</p>
	 */
	@Unique
	private static boolean mite$isTemptedBySalmon(Mob self, ItemStack stack, Player player) {
		// 方法名为历史名（守卫 pin）；**O-184(rx)** 后 tempt 物品 = canonical `rx:11` 的 `yc.fishLargeRaw`
		// ⇒ 指向端口新注册的 `mite:fish_large_raw`（旧指被移除的原版生马哈鱼物品，该诱惑半门永不可达）。
		return stack.is(com.mite.content.MiteFoods.FISH_LARGE_RAW)
				&& player.distanceTo(self) <= 10.0F
				&& self.hasLineOfSight(player);
	}

	/**
	 * **O-184(oq) 修正：`taming_cooldown` 不做 NBT 持久化。**
	 *
	 * <p>canonical `oq.b()/a()`（`oq:19-41`）**只**写/读 `Owner` / `Sitting`，`taming_cooldown`
	 * （`oq:5` 的运行时字段）**从不进存档** ⇒ R196 语义 = **重登后冷却归零、可立即再驯**。
	 * 端口曾把冷却值存/读进实体 NBT（本类旧 {@code mite$saveTamingCooldown}/
	 * {@code mite$loadTamingCooldown}）⇒ **改写了存档语义**，现删除以对齐 R196。
	 */
	// (removed) the addAdditionalSaveData / readAdditionalSaveData injections that saved the cooldown field
}

package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mite.content.R196ArrowPoisonDomain;
import com.mite.content.R196ArrowPoisonHitFrame;
import com.mite.content.R196DamageResults;
import com.mite.content.MiteArrows;
import com.mite.content.MiteEntityIdentity;
import com.mite.content.MitePhaseSpider;

import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 箭命中伤害（{@code uh.l_():334-370}）：
 * <ul>
 *   <li>{@code damage = velocity × av × mult}（{@code av = ItemArrow.getDamage()}）；</li>
 *   <li>{@code mult}：命中亡灵（{@code of.aM()==oj.b}）且为**银箭** → ×1.25；命中骷髅（{@code tr}）→ ×0.25；</li>
 *   <li>暴击（{@code d()}）→ ×(1.5 + rand×0.5)。</li>
 * </ul>
 * 现代 {@code AbstractArrow.onHitEntity} 用 {@code ceil(velocity × baseDamage)}（baseDamage 已被
 * {@code ArrowBaseDamageMixin} 设为 {@code av}）并叠加暴击 {@code random(damage/2+2)}；此处替换命中数值为 R196 公式，
 * 并把现代暴击的 {@code nextInt} 置 0（避免二次叠加）。
 *
 * <p><b>已核（2026-10-30 主线07 FIX，V11）</b>：R196 power 附魔加的是**伤害**而不是速度——
 * {@code wp:61-64} 的 {@code entity_arrow.b(entity_arrow.c() + power*0.5F + 0.5)} 写的是 {@code uh.av}
 * （{@code uh:15} 字段 / {@code uh:623-628} 的 {@code b(double)}、{@code c()}），也就是本类的
 * {@code baseDamage}；端口由 {@code BowPowerEnchantMixin#mite$powerDamageCoefficient} 的
 * {@code setBaseDamage(base + level*0.5F + 0.5)} 落在同一点。改发射速度的是 {@code uh:162-170}
 * （{@code c(x,y,z,velocity,par8)} 归一化后 {@code *= velocity}，含秘银 ×1.25 / 古金属 ×1.1），
 * 端口对应 {@code BowPowerEnchantMixin#mite$bowFamilyVelocity}。
 *
 * <p>A426：独立来源标记对应 {@code uh.shot_by_dispenser}，不保存、不从无 owner 推断；
 * A427 的 MITE 箭发射器生产器接线仍待处理。实际伤害经缓存 float 交给 hurtOrSimulate。
 * {@code data/minecraft/enchantment/power.json}（linear base 1.0 / per_level 0.5，
 * {@code direct_attacker ∈ #minecraft:arrows}）与 {@code BowPowerEnchantMixin} 是否
 * 在同一箭上双重计伤，静态无法定案 ⇒ 需实机。
 */
@Mixin(AbstractArrow.class)
public class ArrowHitDamageMixin implements com.mite.content.MiteArrowDamageView, com.mite.content.MiteArrowDispenserSource {
	/** canonical uh:22/gr:12: independent source flag, deliberately absent from save/read. */
	@org.spongepowered.asm.mixin.Unique
	private boolean mite$shotByDispenser;

	@Override
	public boolean mite$shotByDispenser() {
		return this.mite$shotByDispenser;
	}

	@Override
	public void mite$setShotByDispenser(boolean value) {
		this.mite$shotByDispenser = value;
	}

	/**
	 * 26.3 没有 {@code getBaseDamage()}（{@code AbstractArrow.java:74} 私有字段 {@code baseDamage}，
	 * 只有 {@code setBaseDamage(double)}:673）。@Shadow 直接读该字段，等价于 R196 读 {@code uh.av}：
	 * 只读、不改值、不消耗随机数。
	 */
	@Shadow
	private double baseDamage;

	@Override
	public double mite$baseDamage() {
		return this.baseDamage;
	}

	@org.spongepowered.asm.mixin.Unique
	private float mite$r196HitAmount;
	@org.spongepowered.asm.mixin.Unique
	private boolean mite$r196HasHitAmount;
	/** A-428: uh.java:417 only poisons after entityWasNegativelyAffected(); a cooldown rejection
	 * returns false from hurtServer, so the legacy tail must not draw. */
	@org.spongepowered.asm.mixin.Unique
	private boolean mite$r196NegativeHit;

	@Inject(method = "onHitEntity", at = @At("HEAD"))
	private void mite$resetHitAmount(EntityHitResult hitResult, CallbackInfo ci,
			@Share("r196ArrowPoisonHit") LocalRef<R196ArrowPoisonHitFrame> poisonFrame) {
		this.mite$r196HasHitAmount = false;
		this.mite$r196NegativeHit = false;
		poisonFrame.set(R196ArrowPoisonHitFrame.create());
	}

	@ModifyExpressionValue(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;ceil(D)I"))
	private int mite$r196HitDamage(int original, EntityHitResult hitResult) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		ItemStack arrow = self.getPickupItemStackOrigin();
		float materialDamage = MiteArrows.arrowDamage(arrow);
		if (materialDamage <= 0.0F) {
			return original; // 非 MITE 箭走原版
		}

		Entity owner = self.getOwner();
		// tr:261-264 overwrites uh.av; the material value remains separate for uh:349/362.
		// 26.3 removed getBaseDamage(); read the same private field via @Shadow (read-only, no RNG).
		float arrowDamage = (float) this.baseDamage; // uh.av includes wp:63 Power for player arrows too.
		float velocity = (float) self.getDeltaMovement().length();
		Entity hit = hitResult.getEntity();
		float multiplier = 1.0F;
		if (hit instanceof LivingEntity living) {
			if (MiteArrows.isSilver(arrow) && living.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) {
				multiplier *= 1.25F;
			}
			if (MiteEntityIdentity.isR196Tr(hit)) {
				multiplier *= 0.25F;
			}
		}

		float damage = velocity * arrowDamage * multiplier;
		// uh:348-366: the floor uses ItemArrow.getDamage(), not the shooter-overwritten av.
		float minimumDamage = materialDamage * 2.0F + 2.0F;
		if (owner != null && owner.getClass() == com.mite.content.MiteLongdead.class) {
			minimumDamage += 2.0F;
		} else if (owner != null && owner.getClass() == com.mite.content.MiteLongdeadGuardian.class) {
			minimumDamage += 3.0F;
		}
		if (MiteEntityIdentity.isR196Tr(owner)) {
			// tr:258 always passes launcher_was_enchanted=false, even on a Power bow.
			// Both branches of uh:356-359 therefore give the same floor.
			damage = minimumDamage;
		} else if (this.mite$shotByDispenser()) { // canonical uh:361: explicit source, never inferred from owner.
			if (damage < minimumDamage) {
				damage = minimumDamage;
			}
		}

		// uh:368-369: critical damage follows the skeleton/dispenser floor.
		if (self.isCritArrow()) {
			damage *= 1.5F + self.getRandom().nextFloat() * 0.5F;
		}
		// uh:379-386: the fast burning-arrow cube increment follows critical damage.
		if (self.getRemainingFireTicks() > 0
				&& hit instanceof net.minecraft.world.entity.monster.cubemob.Slime && velocity >= 1.0F) {
			damage += 1.0F;
		}

		// Keep the canonical float for hurtOrSimulate; the host integer is only an
		// internal carrier through its critical branch, whose extra RNG is suppressed.
		this.mite$r196HitAmount = damage;
		this.mite$r196HasHitAmount = true;
		return Mth.ceil(Mth.clamp(damage, 0.0F, 2.147483647E9F));
	}

	/** 现代暴击 {@code random(damage/2+2)} 叠加 → 置 0（R196 暴击已在 {@link #mite$r196HitDamage} 内）。 */
	@Redirect(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"))
	private int mite$suppressModernCrit(RandomSource random, int bound) {
		return 0;
	}

	/**
	 * uh:417-428: the closed ordinary-Pig domain consumes the actual completion receipt.
	 * Unsupported families retain the previous native projection/TAIL behavior. C2's early
	 * owner setter is deliberately unchanged; this does not certify the complete owner order.
	 */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "onHitEntity",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mite$r196RecordHarmed(Entity entity, net.minecraft.world.damagesource.DamageSource source, float amount,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original,
			@Share("r196ArrowPoisonHit") LocalRef<R196ArrowPoisonHitFrame> poisonFrame) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		float actualAmount = this.mite$r196HasHitAmount ? this.mite$r196HitAmount : amount;
		R196ArrowPoisonHitFrame frame = poisonFrame.get();
		var check = R196ArrowPoisonDomain.preflight(self, entity, source, actualAmount);
		boolean hurt;
		if (check.proof() == null) {
			frame.legacyUnsupported(check.reasons());
			hurt = original.call(entity, source, actualAmount);
			this.mite$r196NegativeHit = hurt;
		} else {
			var captured = R196DamageResults.captureDirectInheritedBase(check.proof(),
					() -> original.call(entity, source, actualAmount));
			frame.accept(captured.receipt());
			hurt = captured.value();
		}
		if (frame.state() == R196ArrowPoisonHitFrame.State.READY_NEGATIVE
				|| frame.state() == R196ArrowPoisonHitFrame.State.LEGACY_UNSUPPORTED && hurt) {
			((com.mite.content.MiteR196Projectile) (Object) this).mite$setR196LastEntityHarmed(entity);
		}
		return hurt;
	}

	/** uh:16,560-595,631-633: the launch-time strength is deliberately not serialized. */
	@org.spongepowered.asm.mixin.Unique
	private int mite$r196Punch;

	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/LivingEntity;"
			+ "Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("RETURN"))
	private void mite$r196CapturePunch(net.minecraft.world.entity.EntityType<? extends AbstractArrow> type,
			LivingEntity shooter, net.minecraft.world.level.Level level, ItemStack projectile,
			ItemStack weapon, CallbackInfo ci) {
		if (level instanceof net.minecraft.server.level.ServerLevel && weapon != null
				&& weapon.getItem() instanceof net.minecraft.world.item.BowItem
				&& MiteArrows.arrowDamage(projectile) > 0.0F
				&& (shooter instanceof net.minecraft.world.entity.player.Player || MiteEntityIdentity.isR196Tr(shooter))) {
			this.mite$r196Punch = com.mite.content.MiteEnchantments.itemLevel(weapon, "minecraft:punch");
		}
	}

	/** uh:431-436 and ls:18-19. Retain native knockback for projectiles outside the R196 arrow set. */
	@Inject(method = "doKnockback", at = @At("HEAD"), cancellable = true)
	private void mite$r196ApplyPunch(LivingEntity target, net.minecraft.world.damagesource.DamageSource source, CallbackInfo ci) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		if (MiteArrows.arrowDamage(self.getPickupItemStackOrigin()) <= 0.0F) {
			return;
		}
		ci.cancel();
		if (!(self.level() instanceof net.minecraft.server.level.ServerLevel) || this.mite$r196Punch <= 0) {
			return;
		}
		var velocity = self.getDeltaMovement();
		float horizontalSpeed = (float) Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
		if (horizontalSpeed > 0.0F) {
			target.push(velocity.x * this.mite$r196Punch * 0.6F / horizontalSpeed, 0.1,
					velocity.z * this.mite$r196Punch * 0.6F / horizontalSpeed);
		}
	}

	/** Unique host counter-write has finished; canonical poison precedes Punch/doKnockback. */
	@Inject(method = "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;doKnockback(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V"),
			require = 1, allow = 1)
	private void mite$r196PoisonBeforePunch(EntityHitResult hitResult, CallbackInfo ci,
			@Share("r196ArrowPoisonHit") LocalRef<R196ArrowPoisonHitFrame> poisonFrame) {
		poisonFrame.get().consumeReady(() -> this.mite$r196PoisonFromCurrentLauncher(hitResult));
	}

	/** uh:147-154,426-428. Read once at impact; draw precedes the first fraction query. */
	@org.spongepowered.asm.mixin.Unique
	private void mite$r196PoisonFromCurrentLauncher(EntityHitResult hitResult) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		Entity owner = self.getOwner();
		ItemStack launcher = owner instanceof LivingEntity livingOwner ? livingOwner.getMainHandItem() : ItemStack.EMPTY;
		if (!launcher.isEmpty() && hitResult.getEntity() instanceof LivingEntity living
				&& self.getRandom().nextFloat() < com.mite.content.MiteEnchantments.levelFraction(launcher, "mite:poison", 5)) {
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.POISON,
					160 + com.mite.content.MiteEnchantments.levelFractionOfInteger(launcher, "mite:poison", 5, 240), 0),
					owner instanceof LivingEntity livingOwner ? livingOwner : null);
		}
	}

	/** Exact legacy fallback outside the closed domain. A-428/A-429: the launcher is the shooter's
	 * current held item at impact (uh.java:147-154), and poison only follows a negative result
	 * (uh.java:417-428), so a cooldown rejection without knockback adds none. */
	@Inject(method = "onHitEntity", at = @At("TAIL"))
	private void mite$r196Poison(EntityHitResult hitResult, CallbackInfo ci,
			@Share("r196ArrowPoisonHit") LocalRef<R196ArrowPoisonHitFrame> poisonFrame) {
		poisonFrame.get().consumeLegacyTail(() -> {
			if (!this.mite$r196NegativeHit) return;
			this.mite$r196PoisonFromCurrentLauncher(hitResult);
		});
	}

	/**
	 * R196 {@code uh:413-416}：箭命中**相位蜘蛛**且其闪避（{@code attackEntityFrom} 返回 {@code null}，端口 = 
	 * {@code MitePhaseSpider.hurtServer} 返回 {@code false}）时，箭**不反弹**，而是回落到该 tick 的方块命中
	 * （{@code if (block_collision != null) this.handleCollisionWithBlock(block_collision);}）。
	 *
	 * <p>现代 {@code AbstractArrow.onHitEntity} 在 {@code entity.hurtOrSimulate(...)} 返回 {@code false} 后会走
	 * {@code entity.projectileReceivesSideEffectsOnHit(false)}（{@code Entity} 默认 {@code true}）分支，
	 * 执行 {@code deflect(ProjectileDeflection.REVERSE)} 把箭**反向弹回**，与 R196 不符（R196 仅相位蜘蛛的
	 * {@code attackEntityFrom} 会返回 {@code null}，见 {@code EntityPhaseSpider:157-177}）。
	 *
	 * <p>此处对相位蜘蛛令该判据返回 {@code false} ⇒ 跳过反弹分支，箭按现代运动继续飞行（下一 tick 由
	 * {@code onHitBlock} 命中该方块并嵌入，等价 R196 的方块回落）。**登记（适配）**：非同一 tick 内嵌块；
	 * R196 的 {@code getVelocity() < 1.0F}／{@code entity_immune_to_arrow} 反弹（{@code uh:460-466}）属通用箭反弹，
	 * 不在本条 #28 范围。此改动**波及所有箭**对相位蜘蛛的命中，其它实体不受影响。
	 */
	@ModifyExpressionValue(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;projectileReceivesSideEffectsOnHit(Z)Z"))
	private boolean mite$phaseSpiderEvadeNoBounce(boolean original, EntityHitResult hitResult) {
		return hitResult.getEntity() instanceof MitePhaseSpider ? false : original;
	}

	/**
	 * canonical {@code uh:403-405}（**命中骷髅 {@code tr} 且发射者亦为 {@code tr} ⇒ {@code this.x()}**）**已前移**：
	 * 2026-10-16 roll14b 起该分支落于 {@code R196ArrowFlightMixin.mite$r196StepMoveAndHit}，位置 = canonical
	 * `:407-409`（伤害源/免疫/门）**之前** —— 因 {@code tr} 对「骷髅射出的箭」免疫（{@code tr.isImmuneTo:356-358}），
	 * 若留在本 mixin（伤害分发之内）则免疫短路时**永不执行** ⇒ 箭残留（回退）。
	 */
}

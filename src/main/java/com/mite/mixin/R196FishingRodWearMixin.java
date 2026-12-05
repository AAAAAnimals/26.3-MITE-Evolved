package com.mite.mixin;

import com.mite.content.MiteR196Math;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-304（FS-FISH-05）：浮漂存在期间的鱼竿耐久（canonical {@code ul:355-357}）。
 *
 * <pre>
 * ul:355-357
 *   if (this.af() &amp;&amp; !this.q.I &amp;&amp; this.ac % 5 == 0) {
 *      this.b.getHeldItemStack().tryDamageItem(nb.a, 1, this.b);
 *   }
 * </pre>
 *
 * <p><b>canonical 事实核查（2026-10-22）</b>：{@code ul extends nn} 且**未覆写** {@code af()}，
 * 用的就是 {@code nn.af():2155-2157} = {@code canCatchFire() && (fire > 0 || flagBit0)}，即
 * **浮漂处于着火/岩浆中**；{@code nn.d}（fire）是 private，{@code ul} 里同名 {@code d} 是它自己的坐标字段，
 * 二者无关。因此审计条目里"存在期间每 5 tick 扣 1"的前提不成立——R196 实际只在**浮漂着火**时磨竿。
 * 端口按 canonical 实现（而不是按该前提），并保留 {@code ac % 5}（**不带** entityId 偏移）。
 *
 * <p>{@code tryDamageItem(nb.a, 1, player)} → 现代 {@code ItemStack.hurtAndBreak(1, player, MAINHAND)}。
 *
 * <p><b>F-0677 逐行核对（2026-10-27）</b>：
 * <ul>
 *   <li>物品级门 {@code ye:302 isHarmedBy(nb.a)}（{@code nb.a} = {@code nb.java:2 new nb("inFire")}，
 *       {@code akc:654-656} {@code damage_source.m()} ⇒ {@code isHarmedByFire()}）：{@code xv:8-11}
 *       构造时 {@code super(par1, akc.d, "fishing_rod")} 且 {@code addMaterial(hook_material)}，即**所有**鱼竿
 *       的材料表都含 {@code akc.d}（wood，{@code akc:12 setFlammability(true, true, true)} ⇒ 受火损）
 *       ⇒ 该门恒真，端口对所有鱼竿一致磨竿是正确的。</li>
 *   <li>浮漂材料来源 {@code ul:56 this.material = getHookMaterialFromPlayer(par2EntityPlayer)}
 *       （{@code ul:59-60} 取当时主手 {@code xv.getHookMaterial()}）；{@code ul:481-483}
 *       {@code isHarmedByLava() = material == null || material.isHarmedByLava()}，而
 *       {@code akc:27-32} 仅 adamantium 声明 {@code setHarmedByLava(false)}（netherrack 同）。
 *       端口在构造 RETURN 记录该布尔，{@code akc:654-663} 的 {@code isHarmedBy} 分派由
 *       {@code af()} 的 {@code canCatchFire()} 一项承担。</li>
 *   <li>时序：canonical {@code :355} 位于 {@code tick} 体内（外层条件为「钓手存在」，见 {@code :358}），
 *       在 {@code this.b(u,v,w)} 位置提交之后执行；端口 {@code @Inject(tick, TAIL)} 同序，
 *       且 {@code this.ac}(ticksExisted) 与 {@code tickCount} 同源、都已在 tick 内自增。</li>
 *   <li>不同步项：{@code ye:270-283} 的耐久判定是 {@code new Random()} 逐点 {@code fraction*0.75F}，
 *       现代 {@code hurtAndBreak} 用平台公式；{@code xv:36} 的收线磨损走 {@code nb.j}（另见钓竿 mixin）。</li>
 * </ul>
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(FishingHook.class)
public abstract class R196FishingRodWearMixin extends net.minecraft.world.entity.projectile.Projectile {
	protected R196FishingRodWearMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.projectile.Projectile> type,
			net.minecraft.world.level.Level level) { super(type, level); }
	@org.spongepowered.asm.mixin.Unique private boolean mite$hookHarmedByLava = true;
	@Unique private static final String MITE_CAST_CTOR = "<init>(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;II)V";

	/** ul:45-49. Retain the platform owner and spawn packet. */
	@ModifyArgs(method = MITE_CAST_CTOR, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/FishingHook;snapTo(DDDFF)V"))
	private void mite$r196CastOrigin(Args args) {
		Player owner = (Player) this.getOwner();
		float yaw = owner.getYRot() / 180.0F * (float) Math.PI;
		args.set(0, owner.getX() - MiteR196Math.cos(yaw) * 0.16F);
		args.set(1, owner.getY() + 1.62D - 0.1F);
		args.set(2, owner.getZ() - MiteR196Math.sin(yaw) * 0.16F);
	}

	@Redirect(method = MITE_CAST_CTOR, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/util/RandomSource;triangle(DD)D"))
	private double mite$skipHostCastRandom(RandomSource random, double mean, double deviation) {
		return 0.0D;
	}

	/** ul:51-55,79-95. Exactly three Gaussian draws, x, y, z. */
	@ModifyArg(method = MITE_CAST_CTOR, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/FishingHook;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
	private Vec3 mite$r196CastVelocity(Vec3 ignored) {
		Player owner = (Player) this.getOwner();
		float yaw = owner.getYRot() / 180.0F * (float) Math.PI;
		float pitch = owner.getXRot() / 180.0F * (float) Math.PI;
		double x = -MiteR196Math.sin(yaw) * MiteR196Math.cos(pitch) * 0.4F;
		double y = -MiteR196Math.sin(pitch) * 0.4F;
		double z = MiteR196Math.cos(yaw) * MiteR196Math.cos(pitch) * 0.4F;
		float length = (float) Math.sqrt(x * x + y * y + z * z);
		return new Vec3((x / length + this.random.nextGaussian() * 0.0075F) * 1.5F,
				(y / length + this.random.nextGaussian() * 0.0075F) * 1.5F,
				(z / length + this.random.nextGaussian() * 0.0075F) * 1.5F);
	}

	@Inject(method = MITE_CAST_CTOR, at = @At("RETURN"))
	private void mite$r196CastRotation(Player owner, net.minecraft.world.level.Level level, int luck, int lure, CallbackInfo ci) {
		Vec3 motion = this.getDeltaMovement();
		this.setYRot((float) (Math.atan2(motion.x, motion.z) * 180.0D / Math.PI));
		this.setXRot((float) (Math.atan2(motion.y, (float) motion.horizontalDistance()) * 180.0D / Math.PI));
		this.yRotO = this.getYRot();
		this.xRotO = this.getXRot();
	}

	@Inject(method = "onHitEntity", at = @At("HEAD"))
	private void mite$r196HookDamage(EntityHitResult hit, CallbackInfo ci) {
		if (this.level() instanceof ServerLevel level && hit.getEntity() instanceof LivingEntity living) {
			living.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), 1.0F);
		}
	}

	@Inject(method = "<init>(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;II)V", at = @At("RETURN"))
	private void mite$captureHookMaterial(Player player, net.minecraft.world.level.Level level, int luck, int lure, CallbackInfo ci) {
		// ul:56 stores the hook material at cast time. Only akc.adamantium disables lava harm (:27-30).
		String rod = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).getPath();
		this.mite$hookHarmedByLava = !rod.equals("adamantium_fishing_rod");
	}

	@Override public boolean fireImmune() { return !this.mite$hookHarmedByLava; }
	@Override public boolean hurtServer(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, float amount) {
		// ul:476-487: normal fire never harms hooks; lava damage itself is also rejected.
		if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) return false;
		return super.hurtServer(level, source, amount);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196RodWearWhileBurning(CallbackInfo ci) {
		FishingHook self = (FishingHook) (Object) this;

		if (self.level().isClientSide()) {
			return; // canonical `!this.q.I`
		}

		// canonical af() = nn.af(): canCatchFire() && (fire > 0 || bit0)。
		// ul:470-473 把 canCatchFire() 覆写为 isHarmedByLava()，ul:481-483 = material == null || material.isHarmedByLava()，
		// 故钩子材料为 adamantium 时 af() 恒假（见 mite$captureHookMaterial）。
		// 注意 canonical :355 **没有** isRemoved() 门：该 if 位于 tick 体内、只以「钓手存在（:358 外层）」与
		// af()/客户端/ticks%5 为条件，因此本 tick 刚自我移除的浮漂仍会磨竿一次。端口同口径，不加移除门。
		if (!this.mite$hookHarmedByLava || !(self.isOnFire() || self.isInLava())) {
			return;
		}

		if (self.tickCount % 5 != 0) {
			return; // canonical `this.ac % 5 == 0`（裸 ticksExisted，无偏移）
		}

		Player owner = self.getPlayerOwner();

		if (owner == null) {
			return;
		}

		ItemStack rod = owner.getMainHandItem();

		if (rod.isEmpty()) {
			return;
		}

		rod.hurtAndBreak(1, owner, EquipmentSlot.MAINHAND);
	}
}

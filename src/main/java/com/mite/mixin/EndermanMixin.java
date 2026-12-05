package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteAttachments;
import com.mite.content.MiteCurse;
import com.mite.content.MiteRaycast;
import com.mite.player.MitePlayerData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 末影人：属性（攻击 10、索敌 32、护甲 0）、末影物品激怒、拾取末影物品、死亡掉落所持物品。
 *
 * <p><b>移植注</b>：26.3 的 {@code Enderman} 自身声明 {@code createAttributes}／{@code isBeingStaredBy}
 * ／{@code aiStep}／{@code dropCustomDeathLoot}（{@code javap net.minecraft.world.entity.monster.Enderman} 可证），
 * 故四个注入点均可直接挂在 {@code Enderman}。
 *
 * <p><b>登记（未完成）</b>：R196 {@code isBeingStaredBy} 的随机判定以现代随即源近似实现，随机调用顺序一致。
 */
@Mixin(Enderman.class)
public abstract class EndermanMixin extends net.minecraft.world.entity.monster.Monster {
	protected EndermanMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.monster.Monster> type,
			net.minecraft.world.level.Level level) {
		super(type, level);
	}

	@org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
	private static net.minecraft.network.syncher.EntityDataAccessor<Boolean> DATA_CREEPY;
	@org.spongepowered.asm.mixin.Unique private int mite$stareCalls;
	@org.spongepowered.asm.mixin.Unique private int mite$targetTeleportTicks;
	@org.spongepowered.asm.mixin.Unique private boolean mite$provoked;
	@org.spongepowered.asm.mixin.Unique private net.minecraft.world.entity.LivingEntity mite$previousTarget;
	@org.spongepowered.asm.mixin.Unique private static final net.minecraft.resources.Identifier mite$attackSpeedId =
			net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "r196_enderman_attacking");

	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void mite$r196Damage(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
		// AI-U04：EntityShadow extends tm（EntityShadow.java:1），无 tg 的投射物瞬移/受击瞬移 ⇒ 直接走 Monster.hurtServer。
		if (mite$shadow()) { cir.setReturnValue(super.hurtServer(level, source, damage)); return; }
		if (!mite$ordinary() && !((Object)this instanceof com.mite.content.MiteInvisibleStalker)) return;
		boolean traceDamage = mite$ordinary() && this.entityTags().contains("mite_enderman_damage_trace");
		float healthBefore = this.getHealth();
		boolean affected = super.hurtServer(level, source, damage);
		if (traceDamage && (this.getHealth() != healthBefore || !this.isAlive())) {
			org.slf4j.LoggerFactory.getLogger("MITE-EndermanDamage").info(
					"tick={} uuid={} source={} attacker={} amount={} hp={}->{} pos={} velocity={}",
					level.getGameTime(), this.getUUID(), source.getMsgId(),
					source.getEntity() == null ? "none" : source.getEntity().getType(), damage,
					healthBefore, this.getHealth(), this.position(), this.getDeltaMovement());
		}
		cir.setReturnValue(affected);
		if ((Object)this instanceof com.mite.content.MiteInvisibleStalker || !affected) return;
		var responsible = source.getEntity();
		if (this.isAlive() && responsible != this.getVehicle() && !this.getPassengers().contains(responsible) && responsible != this) {
			this.setTarget(responsible instanceof net.minecraft.world.entity.LivingEntity living ? living : null);
		}
		this.entityData.set(DATA_CREEPY, true);
		if (source.getEntity() instanceof Player) this.mite$provoked = true;
		if (!source.isDirect()) {
			this.mite$provoked = false;
			for (int i = 0; i < 64; i++) if (((com.mite.content.W01EndermanAccess)this).mite$enderRandomTeleport()) break;
		}
	}

	@Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
	private void mite$r196Target(net.minecraft.world.entity.LivingEntity target, CallbackInfo ci) {
		if (!mite$ordinary() && !mite$shadow() && !((Object)this instanceof com.mite.content.MiteInvisibleStalker)) return;
		// tg's j assignment does not intrinsically alter creepy state, a persistent anger timer, or speed.
		super.setTarget(target);
		ci.cancel();
	}

	@Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
	private void mite$r196ServerAi(ServerLevel level, CallbackInfo ci) {
		// AI-U04：Shadow（tm）无 Enderman.customServerAiStep 的日光随机瞬移（EnderMan.java:248-253）。
		if (!mite$ordinary() && !mite$shadow() && !((Object)this instanceof com.mite.content.MiteInvisibleStalker)) return;
		super.customServerAiStep(level);
		ci.cancel();
	}

	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$removeHostEndermanStateMachines(CallbackInfo ci) {
		if (!mite$ordinary()) return;
		// tg inherits the old on.bl controller; modern Enderman generic goals would run a second AI path.
		this.goalSelector.removeAllGoals(goal -> true);
		this.targetSelector.removeAllGoals(goal -> true);
		// on.bl:110-142 追击/近战 + :143 游走（此前缺失 ⇒ 获得目标后只瞬移不追不打）。
		this.goalSelector.addGoal(4, new com.mite.content.MiteEndermanLegacyChaseGoal((Enderman)(Object)this));
		this.goalSelector.addGoal(5, new com.mite.content.MiteR196LegacyStrollGoal((Enderman)(Object)this));
	}

	@Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
	private void mite$r196LivingTick(CallbackInfo ci) {
		// AI-U04：Shadow 同 Stalker，跳过 Enderman.aiStep（传送门粒子/持久愤怒），tm 无这些（EntityShadow.java:37-52 直接 super.c()）。
		if ((Object)this instanceof com.mite.content.MiteInvisibleStalker || mite$shadow()) {
			super.aiStep(); ci.cancel(); return;
		}
		if (!mite$ordinary()) return; // Shadow retains its pre-existing host/own AI, not tg's new state machine.
		Enderman self = (Enderman)(Object)this;
		com.mite.content.W01EndermanAccess teleport = (com.mite.content.W01EndermanAccess)this;
		boolean server = this.level() instanceof ServerLevel;
		if (server && mite$wet()) this.hurtServer((ServerLevel)this.level(), com.mite.content.MiteDamageSources.water(this.level()), 1.0F);
		if (this.mite$previousTarget != this.getTarget()) {
			var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
			speed.removeModifier(mite$attackSpeedId);
			speed.removeModifier(net.minecraft.resources.Identifier.withDefaultNamespace("attacking"));
			if (this.getTarget() != null) speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
					mite$attackSpeedId, (double)6.2F, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
		}
		this.mite$previousTarget = this.getTarget();
		if (server) mite$moveBlock((ServerLevel)this.level(), self);
		// tg:172-183 consumes these twelve entity-RNG doubles on BOTH sides, even where world.spawnParticle is a no-op.
		for (int i = 0; i < 2; i++) {
			double x = this.getX() + (this.random.nextDouble() - 0.5) * this.getBbWidth();
			double y = this.getY() + this.random.nextDouble() * this.getBbHeight() - 0.25;
			double z = this.getZ() + (this.random.nextDouble() - 0.5) * this.getBbWidth();
			double vx = (this.random.nextDouble() - 0.5) * 2.0, vy = -this.random.nextDouble(), vz = (this.random.nextDouble() - 0.5) * 2.0;
			this.level().addParticle(com.mite.content.MiteParticles.UNDERWORLD_PORTAL, x, y, z, vx, vy, vz);
		}
		boolean teleported = false;
		if (this.getTarget() == null && com.mite.content.MiteMoon.isDaytime(this.level()) && server && this.random.nextInt(4) == 0) {
			float brightness = com.mite.content.W07R196Light.entityBrightness(this);
			if (brightness > 0.5F && this.level().canSeeSky(this.blockPosition()) && this.random.nextFloat() * 30.0F < (brightness - 0.4F) * 2.0F) {
				this.setTarget(null); this.entityData.set(DATA_CREEPY, false); this.mite$provoked = false;
				if (teleport.mite$enderRandomTeleport()) teleported = true;
			}
		}
		if (server && !teleported && (this.tickCount + this.getId() * 47) % 20 == 0 && this.random.nextInt(10) == 0
				&& teleport.mite$enderTeleportToValuable()) teleported = true;
		if (server && (mite$wet() || this.isOnFire())) {
			this.setTarget(null); this.entityData.set(DATA_CREEPY, false); this.mite$provoked = false;
			teleport.mite$enderRandomTeleport();
		}
		if (self.isCreepy() && !this.mite$provoked && this.random.nextInt(100) == 0) this.entityData.set(DATA_CREEPY, false);
		this.setJumping(false);
		if (this.getTarget() != null) this.lookAt(this.getTarget(), 100.0F, 100.0F);
		if (server && this.isAlive()) {
			if (this.getTarget() != null) {
				if (++this.mite$targetTeleportTicks > 30) {
					if (this.random.nextInt(2) == 0) {
						if (this.random.nextInt(3) == 0) teleport.mite$enderRandomTeleport();
						else teleport.mite$enderTeleportTowards(this.getTarget());
					}
					this.mite$targetTeleportTicks = 0;
				}
			} else { this.entityData.set(DATA_CREEPY, false); this.mite$targetTeleportTicks = 0; }
		}
		// on.bl:64-71: tg alone calls findPlayerToAttack on every actual untargeted old-AI invocation.
		if (server && this.isAlive() && !this.isNoAi()) {
			if (this.getTarget() != null && !this.getTarget().isAlive()) this.setTarget(null);
			if (this.getTarget() == null) mite$scanForPlayer();
		}
		super.aiStep();
		mite$pickupEnderItems(ci);
		ci.cancel();
	}

	@org.spongepowered.asm.mixin.Unique
	private boolean mite$ordinary() {
		return this.getType() == net.minecraft.world.entity.EntityTypes.ENDERMAN;
	}

	@org.spongepowered.asm.mixin.Unique
	private boolean mite$shadow() {
		return (Object)this instanceof com.mite.content.MiteShadow;
	}

	@org.spongepowered.asm.mixin.Unique
	private boolean mite$wet() {
		return this.isInWater() || this.level().isRainingAt(this.blockPosition())
				|| this.level().isRainingAt(net.minecraft.core.BlockPos.containing(this.getX(), this.getY() + this.getBbHeight(), this.getZ()));
	}

	@org.spongepowered.asm.mixin.Unique
	private void mite$scanForPlayer() {
		Player nearest = null; double nearestDistance = -1.0;
		for (Player player : this.level().players()) {
			if (player.getAbilities().invulnerable || !player.isAlive() || player.isSpectator()) continue;
			double dx = player.getX() - this.getX(), dy = player.getY() - (this.getY() + this.getBbHeight() / 2.0F), dz = player.getZ() - this.getZ();
			double distance = dx * dx + dy * dy + dz * dz;
			double radius = 64.0;
			if (player.isShiftKeyDown()) radius = 64.0 * 0.8F;
			if (player.isInvisible()) radius *= 0.7F * Math.max(0.1F, mite$wornArmor(player) / 4.0F);
			if (distance < radius * radius && (nearestDistance == -1.0 || distance < nearestDistance)
					&& MiteRaycast.canEntityBeSeenFrom(this.level(), player, this.getX(), this.getY() + this.getBbHeight() * 0.85F,
							this.getZ(), Double.MAX_VALUE, false)) {
				com.mite.content.MiteDespawnCounter.refresh(this, -1200);
				nearest = player; nearestDistance = distance;
			}
		}
		if (nearest == null) return;
		if (mite$shouldAttack(nearest)) {
			this.mite$provoked = true;
			if (this.mite$stareCalls == 0) mite$stareSound(nearest);
			if (this.mite$stareCalls++ == 5) { this.mite$stareCalls = 0; this.entityData.set(DATA_CREEPY, true); this.setTarget(nearest); }
		} else this.mite$stareCalls = 0;
	}

	@org.spongepowered.asm.mixin.Unique private static int mite$wornArmor(Player player) {
		int count = 0;
		for (var slot : new net.minecraft.world.entity.EquipmentSlot[] {net.minecraft.world.entity.EquipmentSlot.FEET, net.minecraft.world.entity.EquipmentSlot.LEGS,
				net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.HEAD}) if (!player.getItemBySlot(slot).isEmpty()) count++;
		return count;
	}

	@org.spongepowered.asm.mixin.Unique
	private void mite$moveBlock(ServerLevel level, Enderman self) {
		if (!level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING)) return;
		if (self.getCarriedBlock() == null) {
			if (this.random.nextInt(20) != 0) return;
			int x = net.minecraft.util.Mth.floor(this.getX() - 2.0 + this.random.nextDouble() * 4.0);
			int y = net.minecraft.util.Mth.floor(this.getY() + this.random.nextDouble() * 3.0);
			int z = net.minecraft.util.Mth.floor(this.getZ() - 2.0 + this.random.nextDouble() * 4.0);
			var pos = new net.minecraft.core.BlockPos(x, y, z); var state = level.getBlockState(pos);
			if (!mite$carriable(state)) return;
			self.setCarriedBlock(state); level.removeBlock(pos, false);
			var above = level.getBlockState(pos.above());
			if (com.mite.content.MiteUnderminable.isUnderminable(above)) com.mite.content.MiteUnderminable.tryToFall(level, pos.above(), above);
		} else if (this.random.nextInt(2000) == 0) {
			int x = net.minecraft.util.Mth.floor(this.getX() - 1.0 + this.random.nextDouble() * 2.0);
			int y = net.minecraft.util.Mth.floor(this.getY() + this.random.nextDouble() * 2.0);
			int z = net.minecraft.util.Mth.floor(this.getZ() - 1.0 + this.random.nextDouble() * 2.0);
			var pos = new net.minecraft.core.BlockPos(x, y, z); var below = level.getBlockState(pos.below());
			if (level.getBlockState(pos).isAir() && !below.isAir() && com.mite.content.MiteBlockProperties.standardFormCube(below)) {
				level.setBlock(pos, self.getCarriedBlock(), 3); self.setCarriedBlock(null);
			}
		}
	}

	@org.spongepowered.asm.mixin.Unique private static boolean mite$carriable(net.minecraft.world.level.block.state.BlockState state) {
		var block = state.getBlock();
		return block == net.minecraft.world.level.block.Blocks.GRASS_BLOCK || block == net.minecraft.world.level.block.Blocks.DIRT
				|| block == net.minecraft.world.level.block.Blocks.SAND || block == net.minecraft.world.level.block.Blocks.GRAVEL
				|| com.mite.content.MiteBlocks.isR196Flower(state) || block == net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM
				|| block == net.minecraft.world.level.block.Blocks.RED_MUSHROOM || block == net.minecraft.world.level.block.Blocks.TNT
				|| block == net.minecraft.world.level.block.Blocks.CACTUS || block == net.minecraft.world.level.block.Blocks.CLAY
				|| block == net.minecraft.world.level.block.Blocks.PUMPKIN || block == net.minecraft.world.level.block.Blocks.MELON
				|| block == net.minecraft.world.level.block.Blocks.MYCELIUM;
	}

	/** canonical {@code og:28} {@code food_or_repair_item_pickup_cooldown}（末影人只走贵重物品支 ⇒ 成功置 40，og:652-655）。 */
	@org.spongepowered.asm.mixin.Unique
	private int mite$pickupCooldown;

	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196EndermanAttributes(AttributeSupplier.Builder original) {
		return original.add(Attributes.MAX_HEALTH, 40.0D).add(Attributes.MOVEMENT_SPEED, (double)0.3F)
				.add(Attributes.ATTACK_DAMAGE, 10.0D).add(Attributes.FOLLOW_RANGE, 32.0D).add(Attributes.ARMOR, 0.0D);
	}

	@Inject(method = "isBeingStaredBy", at = @At("HEAD"), cancellable = true)
	private void mite$r196Stare(Player player, CallbackInfoReturnable<Boolean> cir) {
		if ((Object)this instanceof com.mite.content.MiteInvisibleStalker) { cir.setReturnValue(false); return; }
		if (mite$ordinary()) { cir.setReturnValue(mite$shouldAttack(player)); return; }
		// Preserve the pre-existing nonordinary carrier hook; the seven-finding repair is ordinary-only.
		if (!player.level().isClientSide() && this.random.nextInt(3) == 0
				&& ((MitePlayerData)player).mite$hasCurse(MiteCurse.ENDERMEN_AGGRO, true)) { cir.setReturnValue(true); return; }
		if (mite$isEnderItem(player.getMainHandItem()) || mite$isEnderItem(player.getOffhandItem())) { cir.setReturnValue(true); return; }
		if (!player.level().isClientSide()) {
			int count = 0;
			for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
				ItemStack stack = player.getInventory().getItem(slot);
				if (mite$isEnderItem(stack)) count += stack.getCount();
			}
			if (count > 0 && this.random.nextInt(2000) < count) cir.setReturnValue(true);
		}
	}

	@org.spongepowered.asm.mixin.Unique
	private boolean mite$shouldAttack(Player player) {
		// tg.f:77-104: curse roll precedes every other branch; only the held main-hand item exists in R196.
		if (this.random.nextInt(3) == 0 && ((MitePlayerData)player).mite$hasCurse(MiteCurse.ENDERMEN_AGGRO, true)) return true;
		if (mite$isEnderItem(player.getMainHandItem())) { mite$stareSound(player); this.mite$stareCalls = 5; return true; }
		int count = mite$countEnderItems(player);
		if (count > 0 && this.random.nextInt(2000) < count) { mite$stareSound(player); this.mite$stareCalls = 5; return true; }
		if (player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(net.minecraft.world.level.block.Blocks.PUMPKIN.asItem())) return false;
		var direction = player.getViewVector(1.0F).normalize();
		double playerAimY = player.getY() + (double)1.62F + (player.isShiftKeyDown() ? (double)(-0.1185F) : (double)0.12F);
		var delta = new net.minecraft.world.phys.Vec3(this.getX() - player.getX(), this.getBoundingBox().minY + this.getBbHeight() / 2.0F - playerAimY,
				this.getZ() - player.getZ());
		double distance = delta.length();
		return direction.dot(delta.normalize()) > 1.0 - 0.025 / distance
				&& MiteRaycast.canEntityBeSeenFrom(this.level(), this, player.getX(), player.getY() + (double)1.62F
						+ (player.isShiftKeyDown() ? (double)(-0.2385F) : 0.0), player.getZ(), Double.MAX_VALUE, false);
	}

	@org.spongepowered.asm.mixin.Unique
	private void mite$stareSound(Player player) {
		this.level().playSound(null, player.getX(), player.getY() + (double)1.62F, player.getZ(), SoundEvents.ENDERMAN_STARE, this.getSoundSource(), 1.0F, 1.0F);
	}

	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoCarriedBlockLoot(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo ci) {
		if (!mite$ordinary() && !((Object)this instanceof com.mite.content.MiteInvisibleStalker)) return;
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		mite$dropCarriedItems(level, source, killedByPlayer, ci);
		ci.cancel();
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void mite$legacyNonordinaryPickup(CallbackInfo ci) {
		if (!mite$ordinary()) mite$pickupEnderItems(ci);
	}

	@org.spongepowered.asm.mixin.Unique
	private void mite$pickupEnderItems(CallbackInfo ci) {
		Enderman self = (Enderman) (Object) this;
		if (self instanceof com.mite.content.MiteInvisibleStalker || self.level().isClientSide() || !self.isAlive()) {
			return;
		}

		// canonical og:628-631：food_or_repair_item_pickup_cooldown -&gt; refrains_from_pickup
		if (this.mite$pickupCooldown > 0) {
			this.mite$pickupCooldown--;
			return;
		}

		// canonical og:617-619 + 633-664（通用拾取；末影人只命中 tg:123-125 的贵重物品支）。
		// 注：canonical 无任何 tick 相位门（原端口自加的 `tickCount % 40` 已删，见 O-292 报告）。
		ServerLevel server_level = (ServerLevel) self.level();

		for (ItemEntity item : self.level().getEntitiesOfClass(ItemEntity.class,
				self.getBoundingBox().inflate(1.0D, 0.25D, 1.0D))) {   // canonical ss:642 `E.b(1.0, 0.25, 1.0)`
			// ss.canBePickedUpBy:201-216 —— 四道门，顺序照抄
			if (item.isRemoved() || item.hasPickUpDelay()) {                 // ① ss:201-203 `b > 0 => false`
				continue;
			}

			if (item.isOnFire() && !self.fireImmune()) {                     // ② ss:205-207 `af() && isHarmedByFire()`
				continue;
			}

			// ③ ss:209-213 不可携带方块（O-272 `canBeCarried`）：末影人只捡珍珠/末影之眼（非方块）⇒ 恒不触发，登记
			if (!MiteRaycast.canRaycastToEntity(server_level, item.getBoundingBox().getCenter(), self)) {   // ④ ss:216
				continue;
			}

			ItemStack stack = item.getItem();
			if (mite$ordinary() && stack.isDamaged() || !mite$isEnderItem(stack)) {
				continue;
			}
			List<ItemStack> previous = self.getAttached(MiteAttachments.ENDERMAN_ITEMS);
			List<ItemStack> carried = previous == null ? new ArrayList<>() : new ArrayList<>(previous);
			carried.add(stack.copyWithCount(1));
			self.setAttached(MiteAttachments.ENDERMAN_ITEMS, carried);
			stack.shrink(1);

			// og:652-655：进食/修理 400，贵重物品 40
			this.mite$pickupCooldown = 40;

			// og:658：`a("random.pop", 0.2F, ((ab.nextFloat() - ab.nextFloat()) * 0.7F + 1.0F) * 2.0F)`
			float pitch = (self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.7F + 1.0F;
			self.level().playSound(null, self.getX(), self.getY(), self.getZ(), SoundEvents.ITEM_PICKUP,
					self.getSoundSource(), 0.2F, pitch * 2.0F);

			// og:659-663
			if (stack.isEmpty()) {
				item.discard();
			} else {
				((ItemEntityAgeAccessor) item).mite$setAge(-18000);
			}
			if (mite$ordinary()) com.mite.content.MiteDespawnCounter.refresh(self, -2400);
			return;
		}
	}

	@Inject(method = "dropCustomDeathLoot", at = @At("TAIL"))
	private void mite$legacyNonordinaryCarriedItems(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo ci) {
		if (mite$ordinary() || (Object)this instanceof com.mite.content.MiteInvisibleStalker) return;
		List<ItemStack> carried = this.getAttached(MiteAttachments.ENDERMAN_ITEMS);
		if (carried == null || carried.isEmpty()) return;
		for (ItemStack stack : carried) this.spawnAtLocation(level, stack);
		this.setAttached(MiteAttachments.ENDERMAN_ITEMS, new ArrayList<>());
	}

	@org.spongepowered.asm.mixin.Unique
	private void mite$dropCarriedItems(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo ci) {
		Enderman self = (Enderman) (Object) this;
		if (self instanceof com.mite.content.MiteInvisibleStalker) return;
		List<ItemStack> carried = self.getAttached(MiteAttachments.ENDERMAN_ITEMS);
		if (carried == null || carried.isEmpty()) {
			return;
		}
		for (ItemStack stack : carried) {
			ItemEntity dropped = self.spawnAtLocation(level, new ItemStack(stack.getItem(), 1), self.getBbHeight() * 0.5F);
			if (dropped != null && self.isOnFire()) dropped.igniteForSeconds(self.getRandom().nextInt(7) + 2);
		}
		self.setAttached(MiteAttachments.ENDERMAN_ITEMS, new ArrayList<>());
	}

	private static boolean mite$isEnderItem(ItemStack stack) {
		return stack.is(Items.ENDER_PEARL) || stack.is(Items.ENDER_EYE);
	}

	private static int mite$countEnderItems(Player player) {
		int count = 0;
		for (int slot = 0; slot < 40; ++slot) { // R196 main36 + armor4; no offhand/body/saddle slots
			ItemStack stack = player.getInventory().getItem(slot);
			if (!mite$isEnderItem(stack)) {
				continue;
			}
			count += stack.getCount();
		}
		return count;
	}
}

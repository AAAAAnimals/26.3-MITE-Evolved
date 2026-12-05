package com.mite.mixin;

import com.mite.content.MiteBlocks;
import com.mite.content.MiteLivestock;
import com.mite.content.MiteRaycast;
import com.mite.content.MiteSpooked;
import com.mite.content.MiteTrampling;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MITE R148/R127.5：家畜健康（food/water/freedom → well）。出处：{@code EntityLivestock.java}。
 *
 * <p>每 100 tick、且 {@code nextInt(10)>0}（9/10）更新一次 wellness（有食物 +0.1、有水 +0.1、不拥挤 +0.1，否则 -0.005）；
 * 三者最小值 ≥ 0.25 视为健康。仅鸡/牛（含蘑菇牛）/猪/羊具备（见 {@link MiteLivestock#isR196Livestock}）。
 */
@Mixin(Animal.class)
public abstract class LivestockMixin extends net.minecraft.world.entity.AgeableMob implements MiteLivestock {
	protected LivestockMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.AgeableMob> type,
			net.minecraft.world.level.Level level) {
		super(type, level);
	}
	/**
	 * R196 {@code EntityLivestock.c():285} `livestock.canSeeEntity(this)` → {@code of:2223}
	 * → {@code target.canEntityBeSeenFrom(observer.x, observer.eyeY, observer.z, MAX, false)}（#40）。
	 */
	@Unique
	private static boolean mite$canSee(Animal observer, Animal target) {
		if (!(observer.level() instanceof ServerLevel level)) {
			return observer.hasLineOfSight(target);
		}

		return MiteRaycast.canEntityBeSeenFrom(level, target, observer.getX(), observer.getEyeY(), observer.getZ(),
				Double.MAX_VALUE, false);
	}

	/**
	 * R196 {@code og.canPathTo:1464-1472}（{@code EntityLivestock:286} 用 8）：
	 * {@code path = nav.getPathToXYZ(x,y,z,max); if (path == null) return false; final = path.c();
	 * return final.a == x && final.b == y && final.c == z;}
	 *
	 * <p>现代 {@code createPath(pos, max)} 的 {@code max} 是**容差**（终点可偏离目标），
	 * 所以必须显式比对末点坐标，否则"走不到"也会被当作可达。
	 */
	@Unique
	private static boolean mite$canPathTo(Animal walker, Animal target, int maxDistance) {
		BlockPos pos = target.blockPosition();
		net.minecraft.world.level.pathfinder.Path path = com.mite.content.MiteNavigatorFlags.of(walker)
				.findPath(pos.getX(), pos.getY(), pos.getZ(), maxDistance);

		if (path == null) {
			return false;
		}

		net.minecraft.world.level.pathfinder.Node end = path.getEndNode();

		return end != null && end.x == pos.getX() && end.y == pos.getY() && end.z == pos.getZ();
	}

	@Unique private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> MITE_WELL =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Animal.class, net.minecraft.network.syncher.EntityDataSerializers.BYTE);
	@Unique private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> MITE_THIRSTY =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Animal.class, net.minecraft.network.syncher.EntityDataSerializers.BYTE);
	@Unique private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> MITE_MILK =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Animal.class, net.minecraft.network.syncher.EntityDataSerializers.INT);

	// Animal inherits this method from AgeableMob (26.3); add an override instead of injecting into a missing declaration.
	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		// EntityLivestock.a():34-35 and rr.a():22. Non-livestock never consumes these values.
		builder.define(MITE_WELL, (byte) -1);
		builder.define(MITE_THIRSTY, (byte) 0);
		builder.define(MITE_MILK, 0);
	}

	@Unique private void mite$syncWellness() {
		Animal self = (Animal) (Object) this;
		if (!self.level().isClientSide() && MiteLivestock.isR196Livestock(self)) {
			self.getEntityData().set(MITE_WELL, (byte) (Math.min(mite$freedom, Math.min(mite$food, mite$water)) >= 0.25F ? -1 : 0));
			self.getEntityData().set(MITE_THIRSTY, (byte) (mite$water < 0.5F ? -1 : 0));
		}
	}

	@Unique
	private float mite$food;

	@Unique
	private float mite$water;

	@Unique
	private float mite$freedom;

	/** 初始化状态与数值分离：仅控制“是否已按 R196 生成随机初值”，不作为数值哨兵。 */
	@Unique
	private boolean mite$initialized;

	@Unique private int mite$productionCounter;
	@Unique private int mite$milk = 100;
	@Unique private int mite$maxFeathers;
	@Unique private int mite$feathers;
	@Unique private int mite$manurePeriod;
	@Unique private int mite$manureCountdown;
	@Unique private int mite$fireDamageToWool;

	/** R196 EntityLivestock.c():255/262-264：上次践踏所在方块（每 1000 tick 复位）。 */
	@Unique private int mite$lastTrampledX;
	@Unique private int mite$lastTrampledY;
	@Unique private int mite$lastTrampledZ;

	/** R196 EntityLivestock 构造：food/water/freedom = 0.8 + rand·0.2。仅服务端、且仅五类家畜生成权威初值。 */
	@Unique
	private void mite$ensureInit(Animal self) {
		if (!MiteLivestock.isR196Livestock(self)) {
			return; // 非家畜（狼/猫等）不生成健康值、不置 initialized、不消耗随机
		}

		if (this.mite$initialized || self.level().isClientSide()) {
			return; // 客户端不自行随机权威值
		}

		this.mite$initialized = true;
		this.mite$food = 0.8F + self.getRandom().nextFloat() * 0.2F;
		this.mite$water = 0.8F + self.getRandom().nextFloat() * 0.2F;
		this.mite$freedom = 0.8F + self.getRandom().nextFloat() * 0.2F;
		// R196 EntityLivestock:<init>:23-28 and setManurePeriod():370-373.
		// The countdown uses Math.random(), deliberately separate from the entity RNG.
		this.mite$manurePeriod = 24000;
		this.mite$manureCountdown = (int) (Math.random() * this.mite$manurePeriod);
		if (self instanceof net.minecraft.world.entity.animal.chicken.Chicken) this.mite$manurePeriod *= 8 * 2;
		else if (self instanceof net.minecraft.world.entity.animal.pig.Pig
				|| self instanceof net.minecraft.world.entity.animal.sheep.Sheep) this.mite$manurePeriod *= 2;
		// Subclass constructors call setManurePeriod a second time, consuming Math.random again.
		if (this.mite$manurePeriod != 24000)
			this.mite$manureCountdown = (int) (Math.random() * this.mite$manurePeriod);
		if (self instanceof net.minecraft.world.entity.animal.chicken.Chicken) {
			mite$maxFeathers = self.getRandom().nextInt(2) + 1;
			if (mite$maxFeathers > 1 && self.getRandom().nextInt(2) == 0) mite$maxFeathers--;
			mite$feathers = mite$maxFeathers;
		}
	}

	/** 服务端新生：在 Animal 构造尾部初始化（字段初值已就绪，避免首查询/首交互前未初始化）。 */
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("TAIL"))
	private void mite$initOnConstruct(net.minecraft.world.entity.EntityType<?> entityType,
			net.minecraft.world.level.Level level, CallbackInfo ci) {
		mite$ensureInit((Animal) (Object) this);
		mite$syncWellness();
		if ((Object) this instanceof net.minecraft.world.entity.animal.cow.AbstractCow) mite$setMilk(100);
	}

	@Override
	public boolean mite$isWell() {
		mite$ensureInit((Animal) (Object) this);
		Animal self = (Animal) (Object) this;
		return self.level().isClientSide() ? self.getEntityData().get(MITE_WELL) != 0
				: Math.min(this.mite$freedom, Math.min(this.mite$food, this.mite$water)) >= 0.25F;
	}

	@Override
	public boolean mite$isHungry() {
		mite$ensureInit((Animal) (Object) this);
		return this.mite$food < 0.5F;
	}

	@Override
	public boolean mite$isDesperateForFood() {
		mite$ensureInit((Animal) (Object) this);
		return this.mite$food < 0.05F;
	}

	/** R196 {@code EntityLivestock.isThirsty():120-122}（服务端 = {@code water < 0.5F}）。 */
	@Override
	public boolean mite$isThirsty() {
		mite$ensureInit((Animal) (Object) this);
		Animal self = (Animal) (Object) this;
		return self.level().isClientSide() ? self.getEntityData().get(MITE_THIRSTY) != 0 : this.mite$water < 0.5F;
	}

	/** R196 {@code isVeryThirsty():136-138}。 */
	@Override
	public boolean mite$isVeryThirsty() {
		mite$ensureInit((Animal) (Object) this);
		return this.mite$water < 0.25F;
	}

	/** R196 {@code isDesperateForWater():140-142}。 */
	@Override
	public boolean mite$isDesperateForWater() {
		mite$ensureInit((Animal) (Object) this);
		return this.mite$water < 0.05F;
	}

	/** R196 {@code isVeryHungry():128-130}。 */
	@Override
	public boolean mite$isVeryHungry() {
		mite$ensureInit((Animal) (Object) this);
		return this.mite$food < 0.25F;
	}

	@Override
	public void mite$setFood(float food) {
		mite$ensureInit((Animal) (Object) this);
		this.mite$food = mite$clampExact(food);
		mite$syncWellness();
	}

	@Override
	public void mite$adoptWellnessFrom(MiteLivestock first, MiteLivestock second) {
		this.mite$food = mite$clampExact(Math.min(first.mite$getFood(), second.mite$getFood()));
		mite$syncWellness();
		this.mite$water = mite$clampExact(Math.min(first.mite$getWater(), second.mite$getWater()));
		mite$syncWellness();
		this.mite$freedom = mite$clampExact(Math.min(first.mite$getFreedom(), second.mite$getFreedom()));
		mite$syncWellness();
		this.mite$initialized = true;
	}

	@Override
	public void mite$writeLivestock(net.minecraft.world.level.storage.ValueOutput output) {
		// 保证首 tick 前保存也写入有效数值（不写哨兵）。
		mite$ensureInit((Animal) (Object) this);
		// R196 EntityLivestock.b():86-89（键名 food/water/freedom）。
		output.putFloat("food", this.mite$food);
		output.putFloat("water", this.mite$water);
		output.putFloat("freedom", this.mite$freedom);
	}

	@Override
	public void mite$readLivestock(net.minecraft.world.level.storage.ValueInput input) {
		// R196 a():98-100 经 setFood/Water/Freedom → ls.a(v,0,1)（无条件原式夹取）；缺键 g()=0（by:138-143）。
		this.mite$food = mite$clampExact(input.getFloatOr("food", 0.0F));
		mite$syncWellness();
		this.mite$water = mite$clampExact(input.getFloatOr("water", 0.0F));
		mite$syncWellness();
		this.mite$freedom = mite$clampExact(input.getFloatOr("freedom", 0.0F));
		mite$syncWellness();
		this.mite$initialized = true; // 载入即视为已初始化，不得再整组随机重置
		mite$syncWellness();
	}

	@Override
	public void mite$addFood(float food) {
		// R196 addFood():45-47 → setFood(getFood() + food)。
		mite$ensureInit((Animal) (Object) this);
		this.mite$setFood(this.mite$food + food);
	}

	/** R196 {@code EntityLivestock.addWater(float):61-63} → {@code setWater(getWater() + water)}（夹 0..1，{@code :53-57}）。 */
	@Override
	public void mite$addWater(float water) {
		mite$ensureInit((Animal) (Object) this);
		this.mite$water = mite$clampExact(this.mite$water + water);
		mite$syncWellness();
	}
	@Override public int mite$getMilk() { Animal self = (Animal)(Object)this; return self.isBaby() ? 0 : self.getEntityData().get(MITE_MILK); }
	@Override public float mite$getFood() { return mite$food; }
	@Override public float mite$getWater() { return mite$water; }
	@Override public float mite$getFreedom() { return mite$freedom; }
	@Override public int mite$getFeathers() { return mite$feathers; }
	@Override public void mite$setMilk(int milk) {
		Animal self = (Animal) (Object) this;
		if (!self.level().isClientSide()) {
			mite$milk = Math.max(0, Math.min(100, milk));
			self.getEntityData().set(MITE_MILK, mite$milk);
		}
	}

	@Unique private boolean mite$decidedToFlee;
	@Unique private boolean mite$fleeing;

	/** R196 {@code EntityLivestock.considerFleeing:344-349}: flee when the last attacker is within 32.0F. */
	@Override public boolean mite$considerFleeing() {
		Animal self = (Animal) (Object) this;
		net.minecraft.world.entity.Entity attacker = ((com.mite.content.MiteLastHarming) (Object) this).mite$getLastHarmingEntity();
		if (MiteLivestock.isR196Livestock(self) || self instanceof net.minecraft.world.entity.animal.equine.AbstractHorse) {
			// rs.considerFleeing():1445-1448 overrides the generic wounded gate too.
			this.mite$decidedToFlee = attacker != null && self.distanceTo(attacker) < 32.0F;
		} else {
			this.mite$decidedToFlee = attacker != null && !self.isInvertedHealAndHarm()
					&& self.getHealth() / self.getMaxHealth() < 0.2F && !(self.distanceTo(attacker) > 32.0F)
					&& self.getRandom().nextInt(2) == 0;
		}
		return this.mite$decidedToFlee;
	}

	/** R196 {@code EntityLivestock.considerStopFleeing:351-364}. */
	@Override public boolean mite$considerStopFleeing() {
		Animal self = (Animal) (Object) this;
		net.minecraft.world.entity.Entity attacker = ((com.mite.content.MiteLastHarming) (Object) this).mite$getLastHarmingEntity();
		boolean generic = !MiteLivestock.isR196Livestock(self)
				&& !(self instanceof net.minecraft.world.entity.animal.equine.AbstractHorse);
		if (attacker == null || generic && !(self.getHealth() / self.getMaxHealth() < 0.2F)) {
			this.mite$decidedToFlee = false;
			this.mite$fleeing = false;
			return true;
		}
		if (self.distanceTo(attacker) > 40.0F) {
			this.mite$fleeing = false;
			return true;
		}
		return false;
	}

	@Override public boolean mite$hasDecidedToFlee() { return this.mite$decidedToFlee; }
	@Override public boolean mite$isFleeing() { return this.mite$fleeing; }
	@Override public void mite$setFleeing(boolean value) { this.mite$fleeing = value; }

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveWellness(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
		// of.b():402-403: independent flags, including non-livestock Animal subclasses.
		output.putBoolean("has_decided_to_flee", mite$decidedToFlee);
		output.putBoolean("fleeing", mite$fleeing);
		if (MiteLivestock.isR196Livestock((Object) this)) {
			this.mite$writeLivestock(output);
			output.putInt("production_counter", mite$productionCounter);
			output.putInt("manure_countdown", mite$manureCountdown);
			if ((Object)this instanceof net.minecraft.world.entity.animal.chicken.Chicken) {
				output.putInt("max_num_feathers", mite$maxFeathers);
				output.putInt("num_feathers", mite$feathers);
			}
			if ((Object)this instanceof net.minecraft.world.entity.animal.cow.AbstractCow) output.putInt("milk", mite$getMilk());
			// R196 EntityLivestock.b():92: the "spooked by another animal" latch is persisted as a boolean.
			output.putBoolean("has_been_spooked_by_other_animal",
					((MiteSpooked) (Object) this).mite$hasBeenSpookedByOtherAnimal());
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readWellness(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
		mite$decidedToFlee = input.getBooleanOr("has_decided_to_flee", false);
		mite$fleeing = input.getBooleanOr("fleeing", false);
		if (MiteLivestock.isR196Livestock((Object) this)) {
			this.mite$readLivestock(input);
			mite$productionCounter = input.getIntOr("production_counter", 0);
			mite$manureCountdown = input.getIntOr("manure_countdown", 0);
			// rz does not persist fire_damage_to_wool.
			mite$fireDamageToWool = 0;
			if ((Object)this instanceof net.minecraft.world.entity.animal.chicken.Chicken) {
				mite$maxFeathers = input.getIntOr("max_num_feathers", 0);
				mite$feathers = input.getIntOr("num_feathers", 0);
			}
			if ((Object)this instanceof net.minecraft.world.entity.animal.cow.AbstractCow) mite$setMilk(input.getIntOr("milk", 0));
			// R196 EntityLivestock.a():103. getBooleanOr keeps saves written before this key existed loadable
			// (a missing key means "not spooked by another animal").
			((MiteSpooked) (Object) this).mite$setSpookedByOtherAnimal(
					input.getBooleanOr("has_been_spooked_by_other_animal", false));
		}
	}

	@Inject(method = "getBaseExperienceReward", at = @At("HEAD"), cancellable = true)
	private void mite$livestockExperience(ServerLevel level, CallbackInfoReturnable<Integer> cir) {
		if (MiteLivestock.isR196Livestock(this)
				|| (Object) this instanceof net.minecraft.world.entity.animal.equine.AbstractHorse) cir.setReturnValue(0);
	}

	// EntityLivestock.c calls rp.c first: age and love decay precede wellness/production.
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void mite$afterAnimalAiStep(CallbackInfo ci) {
		mite$tickLivestock();
	}

	@Override
	public void mite$tickLivestock() {
		Animal self = (Animal) (Object) this;

		if (self.level().isClientSide()) {
			return;
		}

		if (!MiteLivestock.isR196Livestock(self)) {
			return; // R196 仅鸡/牛（含蘑菇牛）/猪/羊具备家畜健康
		}

		mite$ensureInit(self);
		if (self.tickCount % 100 == 0) {
		// R196 rz.c():59-61: one countdown decrement per 100-tick livestock cycle.
		if (self instanceof net.minecraft.world.entity.animal.sheep.Sheep && mite$fireDamageToWool > 0 && !self.isOnFire())
			mite$fireDamageToWool--;

		// R196 EntityLivestock.c():239-242：每 100 tick 时 `nextInt(10) > 0`（9/10）才调用 updateWellness()。
		if (self.getRandom().nextInt(10) > 0) {

		float benefit = 0.1F;
		float penalty = -0.005F;
		this.mite$food = mite$clampExact(this.mite$food
				+ (mite$isNearFood(self, self instanceof net.minecraft.world.entity.animal.cow.AbstractCow ? 0.01F : 0.0F)
						? benefit : penalty));
		mite$syncWellness();

		if (mite$isNearWater(self)) {
			this.mite$water = mite$clampExact(this.mite$water + benefit);
		mite$syncWellness();
		} else if (self.level().isRainingAt(self.blockPosition())) {
			this.mite$water = mite$clampExact(this.mite$water + benefit / 10.0F);
		mite$syncWellness();
		} else {
			this.mite$water = mite$clampExact(this.mite$water + penalty);
		mite$syncWellness();
		}

		this.mite$freedom = mite$clampExact(this.mite$freedom + (mite$isCrowded(self) ? penalty : benefit));
		mite$syncWellness();
		if (mite$isWell() && !self.isBaby()) mite$productionCounter++;
		}
		if (self instanceof net.minecraft.world.entity.animal.cow.AbstractCow) {
			mite$setMilk(mite$getMilk() + mite$productionCounter);
			mite$productionCounter = 0;
		} else if (self instanceof net.minecraft.world.entity.animal.chicken.Chicken
				&& mite$productionCounter >= 100) {
			if (self.getRandom().nextInt(500) == 0) {
				if (mite$feathers < mite$maxFeathers) mite$feathers++;
				else self.spawnAtLocation((net.minecraft.server.level.ServerLevel) self.level(), net.minecraft.world.item.Items.FEATHER);
				mite$productionCounter -= 100;
			} else if (mite$productionCounter >= 200 && self.getRandom().nextInt(20) == 0) {
				self.playSound(com.mite.content.MiteSounds.MOB_CHICKEN_PLOP, 1.0F,
						(self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.2F + 1.0F);
				self.spawnAtLocation((net.minecraft.server.level.ServerLevel) self.level(), net.minecraft.world.item.Items.EGG);
				mite$productionCounter -= 200;
			}
		} else if (self instanceof net.minecraft.world.entity.animal.pig.Pig
				|| self instanceof net.minecraft.world.entity.animal.sheep.Sheep) {
			mite$productionCounter = 0; // ry/rz.produceGoods
		}
		}
		// R196 EntityLivestock.c():247-251. This runs every tick, after the 100-tick
		// production branch, and does not consume the entity Random until reset.
		if (!self.isBaby() && !mite$isDesperateForFood(self) && --this.mite$manureCountdown <= 0) {
			ItemStack manure = new ItemStack(com.mite.content.MiteMisc.ITEMS.get("manure"));
			self.spawnAtLocation((net.minecraft.server.level.ServerLevel) self.level(), manure);
			this.mite$manureCountdown = this.mite$manurePeriod / 2
					+ self.getRandom().nextInt(this.mite$manurePeriod);
		}

		// R196 EntityLivestock.c():253-270: 成年家畜（!g_()）每移动到一个新方块，即对脚下方块调用
		// onTrampledBy（草方块记录 tramplings、植物被销毁）。last_trampled 每 1000 tick 复位。
		if (!self.isBaby()) {
			if (self.onGround()) {
				if (self.tickCount % 1000 == 0) {
					this.mite$lastTrampledX = this.mite$lastTrampledY = this.mite$lastTrampledZ = 0;
				}

				BlockPos tramplePos = self.blockPosition().below();
				int trampleX = tramplePos.getX();
				int trampleY = tramplePos.getY();
				int trampleZ = tramplePos.getZ();
				if (trampleX != this.mite$lastTrampledX || trampleY != this.mite$lastTrampledY
						|| trampleZ != this.mite$lastTrampledZ) {
					this.mite$lastTrampledX = trampleX;
					this.mite$lastTrampledY = trampleY;
					this.mite$lastTrampledZ = trampleZ;
					BlockState trampled = self.level().getBlockState(tramplePos);
					MiteTrampling.onTrampledBy((ServerLevel) self.level(), tramplePos, trampled, self);
				}
			}
		}

		// R196 EntityLivestock.c():273-275: reset the "spooked by another animal" flag every 4000 world ticks.
		MiteSpooked selfSpooked = (MiteSpooked) (Object) this;
		if (selfSpooked.mite$hasBeenSpookedByOtherAnimal() && self.level().getGameTime() % 4000L == 0L) {
			selfSpooked.mite$setSpookedByOtherAnimal(false);
		}

		// R196 EntityLivestock.c():277-291: a fleeing/spooked livestock spooks nearby visible livestock.
		// The source is driven by the canonical three gates (has_decided_to_flee || fleeing || isSpooked(),
		// :277) and the cadence is getTicksExistedWithOffset() % 20 == 0, i.e. (ticks_existed + entity_id * 47)
		// (nn:308-310). The neighbour filter (:280-284) excludes the same three gates plus the
		// "already spooked by another animal" latch.
		MiteLivestock selfLivestock = (MiteLivestock) (Object) this;
		if ((selfLivestock.mite$hasDecidedToFlee() || selfLivestock.mite$isFleeing() || selfSpooked.mite$isSpooked())
				&& (self.tickCount + self.getId() * 47) % 20 == 0) {
			for (Animal other : self.level().getEntitiesOfClass(Animal.class,
					self.getBoundingBox().inflate(8.0, 4.0, 8.0))) {
				if (other == self || !MiteLivestock.isR196Livestock(other)
						|| !(other instanceof MiteLivestock otherLivestock)
						|| !(other instanceof MiteSpooked otherSpooked)) continue;
				if (otherLivestock.mite$hasDecidedToFlee() || otherLivestock.mite$isFleeing()
						|| otherSpooked.mite$isSpooked() || otherSpooked.mite$hasBeenSpookedByOtherAnimal()
						|| !other.isAlive() || !mite$canSee(other, self)
						|| !mite$canPathTo(other, self, 8)) continue;   // canonical EntityLivestock:286 canPathTo(...,8)
				otherSpooked.mite$setSpookedUntil(
						self.level().getGameTime() + 400L + self.level().getRandom().nextInt(400));
				otherSpooked.mite$setSpookedByOtherAnimal(true);
			}
		}
	}

	@Override
	public void mite$recordFireDamage(boolean damaged) {
		if (!damaged || !((Object)this instanceof net.minecraft.world.entity.animal.sheep.Sheep sheep)
				|| sheep.isSheared()) return;
		if (++mite$fireDamageToWool > 5) {
			sheep.setSheared(true);
			mite$fireDamageToWool = 0;
			sheep.clearFire(); // rz:72 -> nn.B
		}
	}

	@Override
	public boolean mite$tryDropFeather(boolean retainAtLeastOne) {
		Animal self = (Animal) (Object) this;
		if (!(self instanceof net.minecraft.world.entity.animal.chicken.Chicken)
				|| self.isBaby() || self.isDeadOrDying()
				|| mite$feathers < (retainAtLeastOne ? 2 : 1)) return false;
		self.spawnAtLocation((net.minecraft.server.level.ServerLevel) self.level(),
				net.minecraft.world.item.Items.FEATHER);
		mite$feathers--;
		return true;
	}

	@Unique
	private static boolean mite$isDesperateForFood(Animal self) {
		// EntityLivestock.isDesperateForFood is food < 0.05 (canonical :132-134).
		return ((MiteLivestock) self).mite$isDesperateForFood();
	}

	/**
	 * R196 {@code EntityLivestock.willEat:404-405}：仅当 {@code hasFullHealth && !isWell() && !isHungry()} 时拒绝喂食
	 * rp.canEat/og.canEat also reject babies, breeding cooldown and existing love.
	 * onFoodEaten order: add food, attempt love before healing, heal 50% max health.
	 */
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void mite$feedGate(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		Animal self = (Animal) (Object) this;

		if (!MiteLivestock.isR196Livestock(self)) {
			return;
		}

		ItemStack food = player.getItemInHand(hand);
		if (!self.isFood(food)) {
			return;
		}

		// AgeableMob#getAge returns a client sentinel, not the adult cooldown.
		if (self.level().isClientSide()) {
			cir.setReturnValue(self.isBaby() ? InteractionResult.PASS : InteractionResult.CONSUME);
			return;
		}

		mite$ensureInit(self);
		if (!com.mite.content.MiteMoveToFoodItemGoal.willEat(self, food)) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}

		com.mite.content.MiteFoodOrRepairPickup.onFoodEaten(self, food);
		if (!player.getAbilities().instabuild) {
			food.shrink(1);
		}
		cir.setReturnValue(InteractionResult.SUCCESS_SERVER);
	}

	/** R196 rp:b():122-124, adapted to modern Animal.finalizeSpawnChildFromBreeding. */
	@Inject(method = "finalizeSpawnChildFromBreeding", at = @At("TAIL"))
	private void mite$inheritWellness(net.minecraft.server.level.ServerLevel level, Animal partner,
			net.minecraft.world.entity.AgeableMob offspring, CallbackInfo ci) {
		if (offspring instanceof MiteLivestock child && partner instanceof MiteLivestock other
				&& MiteLivestock.isR196Livestock((Object) this)) {
			child.mite$adoptWellnessFrom((MiteLivestock) (Object) this, other);
		}
	}

	/** R196 {@code ls.a(v,0,1)}（{@code ls.java:63-64}）：条件式夹取，保留 {@code -0.0} 语义（不用 Math.max/min）。 */
	/**
	 * R196 {@code EntityLivestock.a(x,y,z):317-326}: path-node weight. A node on/above a food source, or
	 * {@code isNearFood(x,y,z)}, weighs 20.0F; else a node with an open-water column weighs 20.0F.
	 */
	@Inject(method = "getWalkTargetValue", at = @At("HEAD"), cancellable = true)
	private void mite$foodWaterWalkTarget(BlockPos pos, net.minecraft.world.level.LevelReader level,
			CallbackInfoReturnable<Float> cir) {
		Animal self = (Animal) (Object) this;
		if (!MiteLivestock.isR196Livestock(self)) {
			return;
		}

		BlockState here = self.level().getBlockState(pos);
		BlockState below = self.level().getBlockState(pos.below());
		if (!mite$isFoodSource(self, here) && !mite$isFoodSource(self, below)
				&& !mite$isNearFoodAt(self, pos, 0.0F)) {
			if (!mite$isWaterSource(self, pos) && !mite$isWaterSource(self, pos.below())
					&& mite$isNearWaterAt(self, pos)) {
				cir.setReturnValue(20.0F);
			}
			return;
		}

		cir.setReturnValue(20.0F);
	}

	private static float mite$clampExact(float value) {
		return value < 0.0F ? 0.0F : (value > 1.0F ? 1.0F : value);
	}

	/**
	 * R196 {@code EntityLivestock.isNearFood:156-174}：扫描 {@code dx,dz∈[-1,1]、dy∈[-1,floor(P)]}，
	 * 命中 {@code isFoodSource}（**动态分派**，见 {@link #mite$isFoodSource}）。
	 */
	private static boolean mite$isNearFood(Animal self, float chanceOfDestroyingFood) {
		return mite$isNearFoodAt(self, self.blockPosition(), chanceOfDestroyingFood);
	}

	/** R196 {@code EntityLivestock.isNearFood(x,y,z,chance):156-174} 位置版重载（供 walk-target 权重复用）。 */
	private static boolean mite$isNearFoodAt(Animal self, BlockPos origin, float chanceOfDestroyingFood) {
		int height = net.minecraft.util.Mth.floor(self.getBbHeight());

		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= height; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos pos = origin.offset(dx, dy, dz);
					if (mite$isFoodSource(self, self.level().getBlockState(pos))) {
						// EntityLivestock.isNearFood:163-165: destroy the food as eaten (no drops).
						if (chanceOfDestroyingFood > 0.0F
								&& self.getRandom().nextFloat() < chanceOfDestroyingFood) {
							self.level().destroyBlock(pos, false);
						}
						return true;
					}
				}
			}
		}

		return false;
	}

	/**
	 * R196 {@code isFoodSource}（**动态分派**）：
	 * 基类 {@code EntityLivestock:297-300} = {@code aqz.z}（草方块）| {@code aqz.ac}（高草）；
	 * {@code rr}（牛）覆写（{@code rr:123-126}）= {@code aqz.ac}（高草）| {@code aqz.ai}（蒲公英，id37），**不含草方块**；
	 * {@code rw}（蘑菇牛）{@code extends rr} 继承该覆写。
	 * 现代两牛类（{@code Cow}/{@code MushroomCow}）是兄弟（均 extends {@code AbstractCow}），故**分别**判类型。
	 */
	private static boolean mite$isFoodSource(Animal self, BlockState state) {
		if (self instanceof net.minecraft.world.entity.animal.cow.Cow
				|| self instanceof net.minecraft.world.entity.animal.cow.MushroomCow) {
			return state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)
					|| state.is(MiteBlocks.flower("dandelion")); // R196 rr:123-126 = aqz.ac | aqz.ai（蒲公英）
		}

		return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
	}

	/**
	 * R196 {@code EntityLivestock.isNearWaterSource:176-194}：扫描同区域，命中 {@code isWaterSource}
	 * 且其**上方非实心底面**（开阔水面）。
	 */
	private static boolean mite$isNearWater(Animal self) {
		return mite$isNearWaterAt(self, self.blockPosition());
	}

	/** R196 {@code EntityLivestock.isNearWaterSource(x,y,z):180-194} 位置版重载（供 walk-target 权重复用）。 */
	private static boolean mite$isNearWaterAt(Animal self, BlockPos origin) {
		int height = net.minecraft.util.Mth.floor(self.getBbHeight());

		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= height; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos pos = origin.offset(dx, dy, dz);

					if (mite$isWaterSource(self, pos) && !mite$isFlatSolidBottom(self, pos.above())) {
						return true;
					}
				}
			}
		}

		return false;
	}

	/**
	 * R196 {@code isWaterSource:306-311}：{@code aqz.G/F}（水）/{@code aqz.aX/aZ}（雪）恒真；
	 * {@code aqz.bL}（炼药锅）需装水（metadata&gt;0）且 {@code y+1 < 眼高}。
	 */
	private static boolean mite$isWaterSource(Animal self, BlockPos pos) {
		BlockState state = self.level().getBlockState(pos);

		if (state.is(Blocks.WATER) || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK)) {
			return true;
		}

		return state.is(Blocks.WATER_CAULDRON) && pos.getY() + 1 < self.getEyeY();
	}

	/** R196 {@code abw.isBlockFaceFlatAndSolid(x,y,z,BOTTOM)}（{@code abw:6041-6043}）近似：下方为实心支撑面。 */
	private static boolean mite$isFlatSolidBottom(Animal self, BlockPos pos) {
		return self.level().getBlockState(pos).isFaceSturdy(self.level(), pos, net.minecraft.core.Direction.DOWN);
	}

	/**
	 * R196 {@code EntityLivestock.isCrowded:196-198}：{@code !isOutdoors() || 附近 og(≈Mob) 包围盒(2.0,0.5,2.0) 内数量 > 2}。
	 * {@code og extends of}（{@code of}=LivingEntityBase；{@code on/tm extends og}；{@code uf}(玩家)直接 extends of）→ 对应现代 {@code Mob}
	 * （含自身、无额外 isAlive 过滤；默认 selector {@code NO_SPECTATORS} 仅排旁观）。
	 */
	private static boolean mite$isCrowded(Animal self) {
		// R196 nn.isOutdoors:2519-2520 → abw.isOutdoors(x,y,z)：统一走 MiteOutdoors（含上方递归与侧向可通行路径）。
		if (!com.mite.content.MiteOutdoors.isOutdoors(self.level(), self.blockPosition())) {
			return true;
		}

		return self.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
				self.getBoundingBox().inflate(2.0, 0.5, 2.0)).size() > 2;
	}
}

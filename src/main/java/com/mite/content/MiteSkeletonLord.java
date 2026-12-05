package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import com.mite.content.MiteRaycast;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * MITE 骷髅领主（R176）。出处：{@code EntityBoneLord}（{@code extends tr}）。
 *
 * <ul>
 *   <li>{@code az():13-18}：followRange 40、movementSpeed 0.26、attackDamage 5、maxHealth 20；</li>
 *   <li>{@code getExperienceValue():60-62} = 基类 ×3（{@code of:2521}=5 → 15）；</li>
 *   <li>{@code bv():64-67} = 1（生成组大小）；</li>
 *   <li>{@code c():73-129}（每 20 tick）：目标为玩家、≤16 格且可见时，
 *       {@code num_troops_summoned < 6 && rand.nextInt(8) < 7 - n} → 召唤 1 名同族骷髅，
 *       再 {@code rand.nextBoolean()} → 可能再 1 名；</li>
 *   <li>{@code trySummonTroop:131-203}：最多 {@code 48 - n×8} 次尝试，在召唤者 2..12 格内放置。</li>
 * </ul>
 *
 * <p><b>未完成（登记）</b>：{@code c():96-126} 附近同族骷髅的治疗（{@code f(1.0F)}）与
 * {@code setFrenziedByBoneLord(target)}（{@code tr:376-377} 20 tick 狂暴）、{@code num_troops_summoned}
 * 的撤离递减（{@code :107-123}）；R196 {@code getClosestVulnerablePlayer} 的「非创造玩家」语义
 * 以现代 {@code getNearestPlayer(...,false)} 近似。
 *
 * <p><b>2026-10-16 roll14b 落码</b>（{@code trySummonTroop} 的 canonical 化，见
 * {@code reference/single-port/tasks/b-roll14b-bonelord-troop-summon-gap.md}）：
 * ① {@code :152-153} 召唤时**定类型并强制**（{@code forced_skeleton_type}，端口载体 = {@code MiteSkeletonTypeHolder}）；
 * ② {@code :206} `skeleton.a((oi)null)` = **显式 `finalizeSpawn`**（现代 `EntityType.create(level, reason)` 不触发
 * ⇒ 否则装备/类型缺失）；③ {@code :154} 类型条件视线门（{@code type != 0 || canSeeEntity(target,true)}，现代以
 * {@code hasLineOfSight} 近似）；④ {@code :186-196} 近战型到目标的路径门（终点 ≤2.0 平方）。
 */
public class MiteSkeletonLord extends Skeleton {
	/** R196 {@code EntityBoneLord:5/48/54-55} {@code num_troops_summoned}（持久化，byte）。 */
	private int numTroopsSummoned;

	public MiteSkeletonLord(EntityType<? extends Skeleton> type, Level level) {
		super(type, level);
		this.xpReward = 15; // R196 getExperienceValue():5 × 3
	}

	@Override
	public EntityType<? extends Skeleton> getType() {
		return MiteEntities.SKELETON_LORD;
	}

	/** R196 {@code EntityBoneLord:64-67 bv()} = 1。 */
	@Override
	public int getMaxSpawnClusterSize() {
		return 1;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);

		if (this.numTroopsSummoned > 0) {
			output.putByte("num_troops_summoned", (byte) this.numTroopsSummoned);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.numTroopsSummoned = input.getByteOr("num_troops_summoned", (byte) 0);
	}

	/** R196 {@code EntityBoneLord.addRandomEquipment:36-48} + {@code addRandomWeapon:20-33}（锈铁系）。 */
	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
		// tr.a(oi):211-213 initializes type before dispatching addRandomEquipment.
		MiteSkeletonTypeHolder holder = (MiteSkeletonTypeHolder) this;
		if (holder.mite$getSkeletonType() < 0) {
			holder.mite$setSkeletonType(this.mite$r196RandomSkeletonType((ServerLevel) this.level(), this));
		}
		this.mite$addBoneLordEquipment(random);
	}

	/** R196 {@code EntityBoneLord.addRandomWeapon:20-33}：锈铁剑 2；世界天数 ≥10 加战斧 1、≥20 加战锤 1。 */
	protected void mite$addBoneLordEquipment(RandomSource random) {
		List<Item> items = new ArrayList<>();
		List<Integer> weights = new ArrayList<>();
		items.add(mite$item("mite:rusted_iron_sword"));
		weights.add(2);

		long day = MiteWorldAchievements.dayOfWorld(this.level());

		if (day >= 10) {
			items.add(mite$item("mite:rusted_iron_battleaxe"));
			weights.add(1);
		}

		if (day >= 20) {
			items.add(mite$item("mite:rusted_iron_warhammer"));
			weights.add(1);
		}

		mite$pickWeapon(random, items, weights);
		mite$setArmor("rusted_iron");
	}

	/** R196 {@code mi.a(Random,Collection)}：{@code nextInt(Σ权重)} 后逐项减权。 */
	protected final void mite$pickWeapon(RandomSource random, List<Item> items, List<Integer> weights) {
		int total = 0;

		for (int weight : weights) {
			total += weight;
		}

		int roll = random.nextInt(total);

		for (int i = 0; i < items.size(); i++) {
			roll -= weights.get(i);

			if (roll < 0) {
				Item chosen = items.get(i);

				if (chosen != null) {
					ItemStack weapon = new ItemStack(chosen);
					weapon = MiteMobEquipment.randomizeForMob(this, weapon, true); // R196 randomizeForMob
					this.setItemSlot(EquipmentSlot.MAINHAND, weapon);
				}

				return;
			}
		}
	}

	/** R196 {@code EntityBoneLord.addRandomEquipment:44-47}：锈铁靴/腿/胸/头（顺序同 R196）。 */
	protected final void mite$setArmor(String material) {
		mite$setArmorSlot(EquipmentSlot.FEET, "mite:" + material + "_boots");
		mite$setArmorSlot(EquipmentSlot.LEGS, "mite:" + material + "_leggings");
		mite$setArmorSlot(EquipmentSlot.CHEST, "mite:" + material + "_chestplate");
		mite$setArmorSlot(EquipmentSlot.HEAD, "mite:" + material + "_helmet");
	}

	private void mite$setArmorSlot(EquipmentSlot slot, String id) {
		Item armor = mite$item(id);

		if (armor != null) {
			ItemStack stack = new ItemStack(armor);
			stack = MiteMobEquipment.randomizeForMob(this, stack, true); // R196 randomizeForMob
			this.setItemSlot(slot, stack);
		}
	}

	protected static Item mite$item(String id) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getOptional(net.minecraft.resources.Identifier.parse(id)).orElse(null);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		// EntityBoneLord.c():77-79 precedes the 20-tick gate; bz() sets PersistenceRequired.
		if (!this.isPersistenceRequired() && this.getTarget() instanceof Player) {
			this.setPersistenceRequired();
		}

		if ((this.tickCount + this.getId() * 47) % 20 != 0) {   // O-292: getTicksExistedWithOffset() = nn:308-310
			return;
		}

		LivingEntity target = this.getTarget();

		// 视线 = canonical EntityBoneLord.c():84 `!this.canSeeEntity(target)` → of:2223（#40）。
		if (target != null
				&& (target.isDeadOrDying() || this.distanceTo(target) > 16.0
						|| !MiteRaycast.canEntityBeSeenFrom(level, target, this.getX(), this.getEyeY(), this.getZ(),
								Double.MAX_VALUE, false))) {
			target = null;
		}

		if (this.numTroopsSummoned < 6 && target instanceof Player
				&& this.random.nextInt(8) < 7 - this.numTroopsSummoned) {
			this.numTroopsSummoned += this.trySummonTroop(level, target);

			if (this.numTroopsSummoned < 6 && this.random.nextBoolean()) {
				this.numTroopsSummoned += this.trySummonTroop(level, target);
			}
		}

		// R196 EntityBoneLord.c():96-126：附近同族骷髅（16×8×16，可直视）的治疗、狂暴标记与召唤物撤离计数。
		// canonical `EntityBoneLord:96` = `this.q.a(tr.class, …)` ⇒ **tr 族**（= `Skeleton`），非 `AbstractSkeleton`
		// （后者含 wither_skeleton/stray/bogged 等 R196 无对应者 ⇒ 过度授予）。
		for (Skeleton skeleton : level.getEntitiesOfClass(Skeleton.class,
				this.getBoundingBox().inflate(16.0, 8.0, 16.0))) {
			// 视线 = canonical EntityBoneLord.c():100 `entity_skeleton.canSeeEntity(this, true)` → of:2223（#40）。
			if (skeleton != this && !MiteRaycast.canEntityBeSeenFrom(level, this, skeleton.getX(), skeleton.getEyeY(),
					skeleton.getZ(), Double.MAX_VALUE, true)) {
				continue;
			}

			// R196 tr.c():108-110 / EntityBoneLord.c():101-103：受伤则治疗 1。
			if (skeleton.getHealth() < skeleton.getMaxHealth()) {
				skeleton.heal(1.0F);
			}

			if (skeleton instanceof MiteSkeletonLord) {
				continue;
			}

			// R196 tr:376-381 setFrenziedByBoneLord(target)：**无条件**置 20 tick 狂暴，
			// 且仅在自身无目标时才继承召唤者目标（原先只继承目标、没有置狂暴 ⇒ 6 个狂暴消费点全部失效）。
			MiteFrenzy.setFrenziedByBoneLord(skeleton, target);

			// R196 EntityBoneLord.c():107-123（tr:376-381 的部众撤离门）：
			//   if (num_troops_summoned > 0 && class == troop_class
			//       && ((getTarget()==null && healthFraction>=1.0F && rand<0.05F) || despawn_counter >= 0)) {
			//      saved = despawn_counter; despawn_counter = Integer.MAX_VALUE;
			//      if (t()) { tryDespawnEntity(); if (M) num_troops_summoned--; else despawn_counter = saved; }
			//   }
			if (this.numTroopsSummoned > 0 && skeleton.getClass() == this.mite$troopClass()
					&& (skeleton.getTarget() == null && skeleton.getHealth() >= skeleton.getMaxHealth()
						&& this.random.nextFloat() < 0.05F
						|| com.mite.content.MiteDespawnCounter.get(skeleton) >= 0)) {
				int savedDespawnCounter = com.mite.content.MiteDespawnCounter.get(skeleton);
				com.mite.content.MiteDespawnCounter.set(skeleton, Integer.MAX_VALUE);

				if (com.mite.content.MiteDespawnCounter.isDespawnPermitted(skeleton)) { // canonical t()
					boolean wasAlive = skeleton.isAlive();
					skeleton.checkDespawn(); // canonical tryDespawnEntity()

					if (wasAlive && !skeleton.isAlive()) {
						this.numTroopsSummoned--;
					} else {
						com.mite.content.MiteDespawnCounter.set(skeleton, savedDespawnCounter); // 回填
					}
				}
			}
		}
	}

	/** R196 {@code EntityBoneLord.trySummonTroop:131-203}（放置部分）。 */
	private int trySummonTroop(ServerLevel level, LivingEntity target) {
		int maxAttempts = 48 - this.numTroopsSummoned * 8;
		int attempts = 0;

		while (attempts < maxAttempts) {
			Skeleton skeleton = this.mite$createTroopCloseTo(level);

			if (skeleton != null) {

				// canonical :152-153：召唤时**定类型并强制**（`skeleton.getRandomSkeletonType(world)` +
				// `forced_skeleton_type = skeleton_type`）⇒ `tr.a(oi):211-213` 见 forced ≥ 0 时**不再抽 RNG**。
				//（端口 `forced` 载体 = `MiteSkeletonTypeHolder.mite$setSkeletonType`。）
				int skeletonType = this.mite$r196RandomSkeletonType(level, skeleton);
				((MiteSkeletonTypeHolder) skeleton).mite$setSkeletonType(skeletonType);

				// canonical :206 `skeleton.a((oi)null)` = `finalizeSpawn`。⚠ 现代 `EntityType.create(level, reason)`
				// **不**触发 `finalizeSpawn`（`mc-26.3-src EntityType.java:190-216`：仅完整 `create/spawn` 路径
				// `:208` 调用；端口 `R196SpawnEggUseMixin:97` 亦显式补调）⇒ 必须在此补调，否则
				// `populateDefaultEquipmentSlots` 不执行 ⇒ 召唤兵**无武器/无护甲/无类型**（roll14b 取证）。

				if (level.getNearestPlayer(skeleton.getX(), skeleton.getY(), skeleton.getZ(), 4.0, true) == null
						// canonical :154 后半：`skeleton_type != 0 || skeleton.canSeeEntity(target, true)`
						//（登记：现代以 `hasLineOfSight` 近似 R196 `canSeeEntity(...,true)`）
						&& (skeletonType != 0 || skeleton.hasLineOfSight(target))
						&& mite$nearerToLordThanPlayers(level, skeleton)
						&& mite$canBeSeenFromSummoner(level, skeleton)
						// canonical :186-196：近战型（type 2）**额外**要求「到目标、终点 ≤2.0 平方」的路径，否则重试。
						&& (skeletonType != 2 || mite$pathWithin2To(level, skeleton, target))) {
					// R196 EntityBoneLord:204-208 `refreshDespawnCounter(-9600); world.d(skeleton);`
					//（`a((oi)null)` 已在上方补调）`d(target); entityFX(summoned)`。
					com.mite.content.MiteDespawnCounter.set(skeleton, -9600);
					level.addFreshEntity(skeleton);
					skeleton.finalizeSpawn(level, level.getCurrentDifficultyAt(skeleton.blockPosition()),
							EntitySpawnReason.MOB_SUMMONED, null);
					skeleton.setTarget(target);
					com.mite.content.MiteEntityFX.summoned(level, skeleton);   // uh: canonical :208 entityFX(summoned)
					return 1;
				}
			}

			attempts++;
		}

		return 0;
	}

	/**
	 * R196 {@code world.f(x, y, z)}（{@code abw.java:965-967}）：
	 * {@code par2 >= 0 && par2 < 256 ? this.c(x >> 4, z >> 4) : false}。
	 *
	 * <p>两个合取项都得在。现代 {@code Level.hasChunkAt(BlockPos)} 只按 {@code x >> 4}/{@code z >> 4}
	 * 查区块表、**完全不看 Y**，单用它会把 {@code y < 0} 或 {@code y >= 256} 的越界高度误判成「可放置」，
	 * 因此必须显式补回 canonical 的 {@code 0 <= y < 256} 一半。端口各维
	 * （{@code data/mite/dimension_type/mite_overworld.json:52-55} {@code height} 256 / {@code min_y} 0、
	 * {@code mite_underworld.json:24-27} 相同）的世界高度正是 0..255，与 canonical 字面量逐值一致。
	 */
	private static boolean mite$isLoadedWithinWorld(ServerLevel level, int x, int y, int z) {
		return y >= 0 && y < 256 && level.hasChunkAt(new net.minecraft.core.BlockPos(x, y, z));
	}

	/** js.tryCreateNewLivingEntityCloseTo:281-333: one world index, 16 table samples, then one world yaw draw. */
	private Skeleton mite$createTroopCloseTo(ServerLevel level) {
		int originX = this.getBlockX(), originY = net.minecraft.util.Mth.floor(this.getY()), originZ = this.getBlockZ();
		int index = level.getRandom().nextInt();   // `Level.random` 是 protected（Level.java:121）；getRandom() 返回同一个 RandomSource（Level.java:1052）
		var table = MiteRngTables.shared(level);
		for (int attempt = 0; attempt < 16; ++attempt) {
			int dx = table.intMax[++index & 32767] % 25 - 12;
			int dy = table.int7Minus3[++index & 32767];
			int dz = table.intMax[++index & 32767] % 25 - 12;
			int x = originX + dx, y = originY + dy, z = originZ + dz;
			for (int i = 0; i < 8 && MiteAiWorld.isAirOrPassableBlock(level, x, y - 1, z, true); ++i) --y;
			for (int i = 0; i < 8 && !MiteAiWorld.isAirOrPassableBlock(level, x, y, z, true); ++i) ++y;
			int deltaY = y - originY;
			double distanceSq = dx * dx + deltaY * deltaY + dz * dz;
			if (distanceSq < 4 || distanceSq > 144
					|| !mite$isLoadedWithinWorld(level, x, y - 1, z)
					|| !mite$isLoadedWithinWorld(level, x, y, z)
					|| !mite$isLoadedWithinWorld(level, x, y + 1, z)
					|| MiteAiWorld.isAirOrPassableBlock(level, x, y - 1, z, true)
					|| !MiteAiWorld.isAirOrPassableBlock(level, x, y, z, true)
					|| !MiteAiWorld.isAirOrPassableBlock(level, x, y + 1, z, false)) continue;
			double[] resultingY = new double[1];
			if (!MiteWorldGenSpawning.canCreatureTypeSpawnAtLocation(MiteWorldGenSpawning.Type.MONSTER,
					level, x, y, z, false, resultingY)) continue;
			Skeleton skeleton = this.mite$troopType().create(level, EntitySpawnReason.MOB_SUMMONED);
			if (skeleton == null) continue;
			skeleton.snapTo(x + 0.5F, resultingY[0], z + 0.5F, level.getRandom().nextFloat() * 360.0F, 0.0F);
			return skeleton;
		}
		return null;
	}

	/**
	 * R196 {@code EntityBoneLord.getTroopClass:69-71}：{@code isAncientBoneLord() ? EntityLongdead : tr}。
	 * 端口默认 {@code tr} → 现代 {@code Skeleton}；远古领主覆写为 {@code MiteLongdead}。
	 */
	protected EntityType<? extends Skeleton> mite$troopType() {
		return EntityTypes.SKELETON;
	}
	protected Class<? extends Skeleton> mite$troopClass() {
		return this instanceof MiteAncientSkeletonLord ? MiteLongdead.class : Skeleton.class;
	}

	/**
	 * R196 {@code EntityBoneLord:155-162}：召唤物须比任何**存活玩家**更靠近领主，否则弃用该候选
	 * （`distance_sq_to_summoning_bone_lord = skeleton.e(this)`；`!entity_player.aN() <= 0.0F` = 血量 &gt; 0）。
	 */
	private boolean mite$nearerToLordThanPlayers(ServerLevel level, Skeleton skeleton) {
		double distanceSqToLord = skeleton.distanceToSqr(this);

		for (Player player : level.players()) {
			if (!(player.getHealth() <= 0.0F) && skeleton.distanceToSqr(player) < distanceSqToLord) {
				return false;
			}
		}

		return true;
	}

	/**
	 * R196 {@code EntityBoneLord:166-184}：领主可见性门——骷髅眼 → 领主腿（`foot+0.25P`，`<256` 平方）或
	 * → 头（`foot+0.75P`）的 {@code checkForNoBlockCollision(..., for_piercing_projectile)}；两者皆不可见时，
	 * 要求一条**到领主、终点距领主 ≤2.0 平方**的路径。
	 *
	 * <p><b>登记（适配）**：路径 R196 用 `world.getPathEntityToEntity(..., navigator.j/l/m)` 的
	 * canFloat/canPassDoors/canEnterDoors 标志，端口以 `navigation.createPath(pos, 16)` 表达。
	 */
	private boolean mite$canBeSeenFromSummoner(ServerLevel level, Skeleton skeleton) {
		net.minecraft.world.phys.Vec3 eye = skeleton.getEyePosition();
		net.minecraft.world.phys.Vec3 lordLeg = MiteRaycast.footPosPlusFractionOfHeight(this, 0.25F);
		net.minecraft.world.phys.Vec3 lordHead = MiteRaycast.footPosPlusFractionOfHeight(this, 0.75F);

		if (eye.distanceToSqr(lordLeg) < 256.0
				&& MiteRaycast.checkForNoBlockCollision(level, eye, lordLeg, MiteRaycastPolicies.FOR_PIERCING_PROJECTILE)) {
			return true;
		}

		if (eye.distanceToSqr(lordHead) < 256.0
				&& MiteRaycast.checkForNoBlockCollision(level, eye, lordHead, MiteRaycastPolicies.FOR_PIERCING_PROJECTILE)) {
			return true;
		}

		net.minecraft.core.BlockPos lordPos = this.blockPosition();
		net.minecraft.world.level.pathfinder.Path path = MiteNavigatorFlags.findWorldPath(skeleton, lordPos, 16);

		if (path == null) {
			return false;
		}

		net.minecraft.world.level.pathfinder.Node end = path.getEndNode();

		if (end == null) {
			return false;
		}

		double dx = end.x - lordPos.getX();
		double dy = end.y - lordPos.getY();
		double dz = end.z - lordPos.getZ();
		return dx * dx + dy * dy + dz * dz <= 2.0;
	}

	/**
	 * R196 {@code tr.getRandomSkeletonType(world):202-208}：
	 * <pre>
	 * if (world.isTheNether()) return 1;
	 * return this.ab.nextFloat() &lt; (this.isLongdead() ? 0.5 : 0.25) ? 2 : 0;
	 * </pre>
	 * 调用方 = {@code EntityBoneLord:152}（在候选骷髅上调用 ⇒ {@code isLongdead()} 指**该候选**，
	 * 即远古领主的 {@code EntityLongdead} 兵种为 0.5）。
	 *
	 * <p><b>登记（适配）</b>：R196 {@code nn.ab} 为**世界随机源**；现代实体 `random` 为 per-entity
	 * `RandomSource.create()`（`mc-26.3-src Entity.java:254`）⇒ 本处沿用实体 `random`（与同方法既有
	 * 候选位置抽取同源）。同形偏差已由 `NaturalSpawnerMixin` 同类登记。
	 */
	private int mite$r196RandomSkeletonType(ServerLevel level, Skeleton candidate) {
		if (level.dimension() == Level.NETHER) {
			return 1;
		}

		float chance = candidate instanceof MiteLongdead ? 0.5F : 0.25F;   // isLongdead()
		return candidate.getRandom().nextFloat() < chance ? 2 : 0;
	}

	/**
	 * R196 {@code EntityBoneLord:186-196}：近战型（type 2）需一条「到**目标**」的路径且**终点距目标 ≤2.0 平方**
	 * （{@code world.a(skeleton, target_x, target_y, target_z, 16.0F, navigator.j, false, navigator.l, navigator.m)}
	 * 的 {@code final_point}）。与 {@link #mite$canBeSeenFromSummoner} 同法（端口以
	 * {@code navigation.createPath(pos, 16)} + 末节点距离表达；R196 的 navigator.j/l/m 标志为登记近似）。
	 */
	private boolean mite$pathWithin2To(ServerLevel level, Skeleton skeleton, LivingEntity target) {
		net.minecraft.core.BlockPos targetPos = target.blockPosition();
		net.minecraft.world.level.pathfinder.Path path = MiteNavigatorFlags.findWorldPath(skeleton, targetPos, 16);

		if (path == null) {
			return false;
		}

		net.minecraft.world.level.pathfinder.Node end = path.getEndNode();

		if (end == null) {
			return false;
		}

		double dx = end.x - targetPos.getX();
		double dy = end.y - targetPos.getY();
		double dz = end.z - targetPos.getZ();
		return dx * dx + dy * dy + dz * dz <= 2.0;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityBoneLord.az():13-18（extends tr）：followRange 40、movementSpeed 0.26、attackDamage 5、maxHealth 20。
		return Skeleton.createAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.ATTACK_DAMAGE, 5.0);
	}
}

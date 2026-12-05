package com.mite.mixin;


import com.mite.content.MiteAiWorld;
import com.mite.content.MiteAttachments;
import com.mite.content.MiteDespawnCounter;
import com.mite.content.MiteHellhound;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.AgeableWaterCreature;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 生物消失规则（{@code og.tryDespawnEntity:743-765} + {@code og.t:734-741} + {@code tm.t:244-254}）。
 *
 * <pre>
 * tryDespawnEntity():
 *   if (isPersistenceRequired()) despawn_counter = 0;
 *   else if (despawn_counter >= 200) {
 *      player = closestPlayer(-1)
 *      if (player != null) {
 *         dx, dy, dz = player - this;
 *         hour_of_grace = getHourOfDay() == 5;
 *         if (!hour_of_grace) dy *= 2.0;
 *         distance_sq = dx² + dy² + dz²;
 *         if (distance_sq > 256 &amp;&amp; contained_items.isEmpty() &amp;&amp; this.t()) this.x();   // discard
 *         else despawn_counter = (int)(Math.random() * 100.0) - 50;
 *      }
 *   }
 *
 * og.t():  if (isConsideredInViewOfAnyPlayerForDespawningPurposes()) { refreshDespawnCounter(this instanceof se ? -9600 : -400); return false; } return true;
 * rp.t():  非 Hellhound 且 despawn_counter&lt;800 → false；1024 内最近玩家 || 16x1 内橡木栅栏 → counter=0；false；
 *          despawn_counter&lt;=2400 → false；否则 super.t()          // 动物专用门
 * tm.t():  if (!super.t()) return false; else { player = closestPlayer(48, alive);
 *             if (player != null &amp;&amp; canPathTo(player, 48)) { refreshDespawnCounter(-1200); return false; } return true; }
 * refreshDespawnCounter(v): if (despawn_counter &gt; v) despawn_counter = v;
 * isConsideredInViewOfPlayerForDespawningPurposes(player): !ghost &amp;&amp; !tournament &amp;&amp;
 *   (dist_sq &lt;= 4096 || nn.a(dist_sq) 渲染距离门) &amp;&amp; 玩家眼到实体三处高度（0.75H / 0.1 / H+0.5）有视线。
 * despawn_counter 每实体 tick +1（{@code abw:2515}），NBT 持久化（{@code nn:1763/1861}）。
 * </pre>
 *
 * <p><b>登记（近似）</b>：{@code nn.a(dist_sq)} 的渲染距离门按 canonical 逐行实现
 * （{@link #mite$isWithinDespawnRenderDistance}；{@code nn.l = 1.0} @ {@code nn:98} ⇒ {@code 64*l} 项生效，
 * 活体 bound = 平均边长×64×1.25，僵尸约 84 格），
 * 但"客户端渲染距离设置"在服务端取不到 ⇒ 以服务端 {@code view-distance} 作同义代理
 * （{@code >=10→2048 / >=6→1024 / 其余→512}，取不到时回落 canonical {@code atv.O == null} 分支 2048）。
 */
@Mixin(Mob.class)
public abstract class R196DespawnMixin implements MiteDespawnCounter {
	@Unique
	private int mite$despawnCounter;

	@Override
	public void mite$setDespawnCounter(int value) {
		this.mite$despawnCounter = value;
	}

	@Override
	public int mite$getDespawnCounter() {
		return this.mite$despawnCounter;
	}

	@Override
	public boolean mite$isDespawnPermitted() {
		return this.mite$t((Mob) (Object) this); // canonical og.t():734-741 + tm.t():244-254
	}

	@Override
	public void mite$refreshDespawnCounter(int value) {
		if (this.mite$despawnCounter > value) {
			this.mite$despawnCounter = value;
		}
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$incrementDespawnCounter(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;

		if (!self.level().isClientSide()) {
			this.mite$despawnCounter++;
		}
	}

	@Inject(method = "checkDespawn", at = @At("HEAD"), cancellable = true)
	private void mite$r196CheckDespawn(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		Level level = self.level();
		ci.cancel();

		if (level.getDifficulty() == Difficulty.PEACEFUL && !self.getType().isAllowedInPeaceful()) {
			self.discard();
			return;
		}

		if (self.isPersistenceRequired()) {
			this.mite$despawnCounter = 0;
			return;
		}

		if (this.mite$despawnCounter >= 200) {
			Player player = level.getNearestPlayer(self, -1.0);

			if (player != null) {
				double dx = player.getX() - self.getX();
				double dy = player.getY() - self.getY();
				double dz = player.getZ() - self.getZ();
				boolean hourOfGrace = mite$hourOfDay(level) == 5;

				if (!hourOfGrace) {
					dy *= 2.0;
				}

				double distanceSq = dx * dx + dy * dy + dz * dz;

				if (distanceSq > 256.0 && mite$containedItemsEmpty(self) && this.mite$t(self)) {
					self.discard();
				} else {
					// canonical og:761 —— 全局 java.lang.Math.random()，非实体 RNG
					this.mite$despawnCounter = (int) (Math.random() * 100.0) - 50;
				}
			}
		}
	}

	/** R196 {@code og.t:734-741} + {@code tm.t:244-254} + {@code rp.t:234-252}（动物专用门）。 */
	@Unique
	private boolean mite$t(Mob self) {
		// tv.t(): witches never permit natural despawning.
		if (self instanceof net.minecraft.world.entity.monster.Witch) {
			return false;
		}
		// canonical ub.t():162-165 —— 村民（ub extends nk）直接覆写 `protected boolean t() { return false; }`
		// ⇒ 永不因 tryDespawnEntity 被 discard。端口此前只特判 Witch，漏了村民，导致新生成村民
		// 在 despawn_counter 达 200 后被原版 checkDespawn 清掉（实测 191 tick 消失）。
		if (self instanceof net.minecraft.world.entity.npc.villager.Villager) {
			return false;
		}
		// canonical tw.java:330-332 —— 僵尸覆写 `t()`：
		//   `!bV() && !wasVillagerThatWasGeneratedWithVillage() ? super.t() : false`
		// 注意：`bV()`（tw:334-336）读的是数据位 **14** = 「正在被治愈转化」（tw:108 l_() 用它倒计时 bs、
		// tw:217 存 ConversionTime），**不是**村民位 13（`bT()`）；`wasVillagerThatWasGeneratedWithVillage()`
		// 在 tw:325-327 恒 false。⇒ 只有**正在治愈中的**僵尸村民不消失；野生僵尸村民按普通僵尸 super.t() 消失。
		// 2026-11-12 总测修复：此前对所有 ZombieVillager 返回 false ⇒ 每夜 5% 村民位僵尸永久累积
		// （实测 128 格内 45 只僵尸村民 vs 1 只普通僵尸）。
		if (self instanceof net.minecraft.world.entity.monster.zombie.ZombieVillager zombieVillager
				&& zombieVillager.isConverting()) {
			return false;
		}
		// canonical rp:234-252 —— 普通动物（rp = EntityAnimal）的专用门，**先于** super.t() 执行：
		//   非 Hellhound 时：
		//     despawn_counter < 800                      → false（不消失）
		//     1024 内最近玩家 || 16 格水平/1 格垂直内有橡木栅栏 → despawn_counter = 0；false
		//     despawn_counter <= 2400                    → false
		//   然后才落回 super.t()
		if (self instanceof Animal && !(self instanceof MiteHellhound)) {
			R196DespawnMixin accessor = (R196DespawnMixin) (Object) self;

			if (accessor.mite$despawnCounter < 800) {
				return false;
			}

			// abw:4927-4943 getClosestPlayer(u,v,w,1024.0,false)：modern getNearestPlayer(entity, dist) 同语义
			// （均排除旁观者、含创造、strictly < 1024²）；aqz.be.cF = id 85 "fence"
			if (self.level().getNearestPlayer(self, 1024.0) != null
					|| MiteAiWorld.blockTypeIsNearTo(self.level(), Blocks.OAK_FENCE,
						self.getX(), self.getY(), self.getZ(), 16, 1)) {
				accessor.mite$despawnCounter = 0;
				return false;
			}

			if (accessor.mite$despawnCounter <= 2400) {
				return false;
			}
		}

		if (mite$isConsideredInViewOfAnyPlayer(self)) {
			// canonical og:736 —— 水生动物（se）刷新 -9600，其余 -400
			mite$refresh(self, self instanceof AgeableWaterCreature ? -9600 : -400);
			return false;
		}

		// canonical tm:243-256（火元素覆写链）**不**限定 Monster：MITE 火元素 extends tm extends on，
		// 在端口映射为 IronGolem 子类（非 Monster），此前的 instanceof Monster 会把它的 48 格寻路保护整段跳过（SF-0016）。
		// canonical {@code tm:243-256}（48 格寻路保护）只属于 {@code tm} 子类。R196 中 {@code tm} 是 MITE 敌对生物基类
		// （EntityArachnid / EntityAnimalWatcher / EntityFireElemental / EntityInvisibleStalker / EntityShadow /
		//  EntityWight / tq 蠹虫族 / tr 骷髅族 / tf 苦力怕族 / tg 末影人族 / tv 女巫 / tw 亡魂族 全部 extends tm）。
		// 端口以 `Monster` + 两个 IronGolem 子类（火/土元素）作为同义集合；**必须排除**
		// `MiteGelatinousCube`（含 Blob/Jelly/Ooze/Pudding）：canonical {@code EntityCubic.java:1} `extends og`
		// （**不是** tm）、{@code EntityGelatinousCube.java:1} `extends EntityCubic`，且两者都未覆写 {@code t()}，
		// ⇒ 凝胶方块只走 og.t() 的视野门，没有 48 格寻路保护；端口映射成 Slime(=Monster) 会误加此门。
		if ((self instanceof Monster && !(self instanceof com.mite.content.MiteGelatinousCube))
				|| self instanceof com.mite.content.MiteFireElemental
				|| self instanceof com.mite.content.MiteEarthElemental) {
			Player player = self.level().getNearestPlayer(self, 48.0);

			if (player != null && player.isAlive() && mite$canPathTo(self, player)) {
				mite$refresh(self, -1200);
				return false;
			}
		}

		return true;
	}

	@Unique
	private static void mite$refresh(Mob self, int value) {
		R196DespawnMixin accessor = (R196DespawnMixin) (Object) self;

		if (accessor.mite$despawnCounter > value) {
			accessor.mite$despawnCounter = value;
		}
	}

	/** R196 {@code og.isConsideredInViewOfAnyPlayerForDespawningPurposes:722-731}。 */
	@Unique
	private static boolean mite$isConsideredInViewOfAnyPlayer(Mob self) {
		if (!(self.level() instanceof ServerLevel level)) {
			return false;
		}

		for (Player player : level.players()) {
			if (mite$isConsideredInViewOfPlayer(self, player)) {
				return true;
			}
		}

		return false;
	}

	/**
	 * R196 {@code nn.a(dist_sq):1738-1756}（"渲染距离门"）：
	 * <pre>
	 * int render_distance = atv.O == null ? 0 : atv.O.u.getRenderDistance();
	 * float threshold_distance_sq = render_distance == 0 ? 2048.0F : (render_distance == 1 ? 1024.0F : 512.0F);
	 * boolean longer_distance_candidate = this instanceof of;          // 活体恒 true
	 * if (longer_distance_candidate &amp;&amp; par1 &lt; threshold_distance_sq) return true;
	 * if ((this instanceof ss || this instanceof oa) &amp;&amp; par1 &lt; threshold_distance_sq / 2.0F) return true;
	 * double var3 = this.E.b();                                        // 包围盒平均边长
	 * var3 *= 64.0 * this.l;                                           // nn.l
	 * if (longer_distance_candidate) var3 *= 1.25;
	 * return par1 &lt; var3 * var3;
	 * </pre>
	 *
	 * <p><b>canonical 事实核查（2026-10-22，二次修订）</b>：{@code nn.l} 在构造器
	 * {@code nn.java:98} 明确赋值 {@code this.l = 1.0}（字段 {@code public double l} @ {@code nn:9}）
	 * ⇒ {@code var3 = 平均边长 × 64.0 × 1.0}，活体再 {@code × 1.25}。
	 * 僵尸平均边长 ≈ 1.05 ⇒ bound ≈ 84 格（平方 ≈ 7056）；此前端口误写 {@code * 0.0}
	 * 使 bound 恒 0，导致 45~84 格区间的怪被误判"不在视野"。
	 *
	 * <p>阈值取法：R196 直读客户端 {@code atv.O.u.getRenderDistance()}（0=远 / 1=普通 / ≥2=近，1.6.4 GameSettings 档位）。
	 * 现代服务端拿不到客户端设置，端口以服务端 {@code view-distance} 作同义代理：
	 * {@code >=10 → 0(2048)}、{@code >=6 → 1(1024)}、其余 {@code → 2(512)}；
	 * 取不到时按 canonical {@code atv.O == null} 分支回落 0（2048）。
	 */
	@Unique
	private static float mite$despawnThresholdDistanceSq(Mob self) {
		int viewDistance = -1;

		if (self.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
			try {
				viewDistance = serverLevel.getServer().getPlayerList().getViewDistance();
			} catch (RuntimeException ignored) {
				viewDistance = -1;
			}
		}

		int renderDistance = viewDistance < 0 ? 0 : (viewDistance >= 10 ? 0 : (viewDistance >= 6 ? 1 : 2));

		return renderDistance == 0 ? 2048.0F : (renderDistance == 1 ? 1024.0F : 512.0F);
	}

	@Unique
	private static boolean mite$isWithinDespawnRenderDistance(Mob self, double distanceSq) {
		float thresholdDistanceSq = mite$despawnThresholdDistanceSq(self);

		if (distanceSq < thresholdDistanceSq) {
			return true; // longer_distance_candidate = instanceof of（活体恒 true）
		}

		double averageEdge = mite$averageEdgeLength(self);
		double bound = averageEdge * 64.0 * 1.0 * 1.25; // nn.l = 1.0（nn:98），活体 ×1.25

		return distanceSq < bound * bound;
	}

	/** R196 {@code atc.b()}：包围盒三轴平均边长。 */
	@Unique
	private static double mite$averageEdgeLength(Mob self) {
		net.minecraft.world.phys.AABB box = self.getBoundingBox();

		return ((box.maxX - box.minX) + (box.maxY - box.minY) + (box.maxZ - box.minZ)) / 3.0;
	}

	/** R196 {@code og.isConsideredInViewOfPlayerForDespawningPurposes:681-721}。 */
	@Unique
	/** R196 {@code uf.isZevimrgvInTournament():2727-2729} = {@code is.isTournament() && is.isZevimrgv()}：锦标赛/反作弊系统，EX-02 禁移植 ⇒ 恒 false。 */
	private static boolean mite$isZevimrgvInTournament(Player player) {
		return false;
	}

	@Unique
	private static boolean mite$isConsideredInViewOfPlayer(Mob self, Player player) {
		if (!(self.level() instanceof ServerLevel level)) {
			return false;
		}

		// canonical {@code og:682} 的外层门：{@code if (!player.isGhost() && !player.isZevimrgvInTournament())}。
		//   isGhost()                 → isSpectator()（既有映射）
		//   isZevimrgvInTournament()  → 恒 false：{@code uf.isZevimrgvInTournament():2727-2729} =
		//                               {@code is.isTournament() && is.isZevimrgv()}，属于 MITE 原版反作弊/锦标赛系统，
		//                               按项目红线（EX-02 禁移植反作弊）不移植；结构保留、常量 false
		//                               （同 MiteCubeAi.java:242-243、MiteRaycast.java:662 的既有约定）。
		if (player.isSpectator() || mite$isZevimrgvInTournament(player)) {
			return false;
		}

		double dx = player.getX() - self.getX();
		double dy = player.getY() - self.getY();
		double dz = player.getZ() - self.getZ();
		double distanceSq = dx * dx + dy * dy + dz * dz;

		if (distanceSq > 4096.0 && !mite$isWithinDespawnRenderDistance(self, distanceSq)) {
			return false;
		}

		// R196 og:689-718：玩家眼位 → 实体四处高度（foot+0.75P / foot+0.1 / foot+P+0.5，末次玩家眼位 +1.0），
		// 逐条 `abw.checkForLineOfSight(origin, limit, ignore_leaves=false)`（= for_vision_standard 方块射线）。
		net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
		double footY = self.getY();
		double height = self.getBbHeight();

		return com.mite.content.MiteRaycast.checkForLineOfSight(level, eye,
					new net.minecraft.world.phys.Vec3(self.getX(), footY + height * 0.75F, self.getZ()), false)
				|| com.mite.content.MiteRaycast.checkForLineOfSight(level, eye,
					new net.minecraft.world.phys.Vec3(self.getX(), footY + 0.1, self.getZ()), false)
				|| com.mite.content.MiteRaycast.checkForLineOfSight(level, eye,
					new net.minecraft.world.phys.Vec3(self.getX(), footY + height + 0.5, self.getZ()), false)
				|| com.mite.content.MiteRaycast.checkForLineOfSight(level, eye.add(0.0, 1.0, 0.0),
					new net.minecraft.world.phys.Vec3(self.getX(), footY + height + 0.5, self.getZ()), false);
	}

	/**
	 * R196 {@code og.canPathTo:1464-1472}：
	 * <pre>
	 * path = this.k().getPathToXYZ(x, y, z, max_distance);
	 * if (path == null) return false;
	 * final_point = path.c();
	 * return final_point.a == x &amp;&amp; final_point.b == y &amp;&amp; final_point.c == z;
	 * </pre>
	 * 现代 {@code createPath(pos, max)} 的 {@code max} 是**容差**（终点可偏离目标），非 R196 的语义，
	 * 因此必须显式比对末点，否则"走不到"也会被当成可达。
	 */
	@Unique
	private static boolean mite$canPathTo(Mob self, Player player) {
		BlockPos target = player.blockPosition();
		// canonical `og.canPathTo:1464-1472` 以 max_distance=48 调 `rf.getPathToXYZ:62-63` → `alg:33-35`
		// **先把上限夹到 32.0F**：`if (max_path_length > 32.0F) { max_path_length = 32.0F; }`，
		// 且 `alg` 用 `distanceToSq < max_path_length²` 做距离上限（距离式，非展开节点数）。
		// ⇒ tm.t() 的 48 实际生效值恒为 32；端口必须传 32（传 48 会放宽此门）。
		Path path = self.getNavigation().createPath(target, 0, 32);

		if (path == null) {
			return false;
		}

		Node end = path.getEndNode();

		return end != null && end.x == target.getX() && end.y == target.getY() && end.z == target.getZ();
	}

	/**
	 * R196 {@code og:758 this.contained_items.isEmpty()}。
	 *
	 * <p>canonical 的 {@code contained_items}（{@code of:67}）挂在整个 {@code of}（EntityLivingBase）上，唯一两个写入点：
	 * <ul>
	 *   <li>{@code og:645-646}：{@code willPickupAsValuable} 为真时把物品 id 记入 —— 全树只有 {@code tg}（末影人）覆写，
	 *       且仅限末影珍珠 / 末影之眼（{@code tg:122-125}）⇒ 端口 {@link MiteAttachments#ENDERMAN_ITEMS}；</li>
	 *   <li>{@code of:1326-1341}：**箭回收**——身上拔出的箭按几率记入（{@code addContainedItem(item_arrow)}）
	 *       ⇒ 端口用"身上仍插着箭"（{@code getArrowCount() > 0}）表达。</li>
	 * </ul>
	 * 两个来源都为空才算空（原先只看末影人容器 ⇒ 插着箭的怪会被误判为可消失）。
	 */
	@Unique
	private static boolean mite$containedItemsEmpty(Mob self) {
		java.util.List<?> carried = self.getAttached(MiteAttachments.ENDERMAN_ITEMS);
		boolean noValuables = carried == null || carried.isEmpty();

		return noValuables && self.getArrowCount() <= 0;
	}

	/**
	 * R196 {@code abw.getHourOfDay:2494-2496} = {@code getAdjustedTimeOfDay()/1000}，
	 * 其中 {@code getAdjustedTimeOfDay:1667-1669} = {@code (unadjusted_time_of_day + 6000) % 24000}。
	 * 漏掉 +6000 会让"宽限小时 5"整体偏移 6 小时（原版 5 点 = 原始 23000-23999）。
	 */
	@Unique
	private static int mite$hourOfDay(Level level) {
		return (int) (((level.getOverworldClockTime() + 6000L) % 24000L) / 1000L);
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveDespawnCounter(ValueOutput output, CallbackInfo ci) {
		output.putInt("mite_despawn_counter", this.mite$despawnCounter);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadDespawnCounter(ValueInput input, CallbackInfo ci) {
		this.mite$despawnCounter = input.getIntOr("mite_despawn_counter", 0);
	}
}

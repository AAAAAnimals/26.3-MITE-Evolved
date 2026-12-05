package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * R196 成就授予（canonical {@code WorldInfoShared.unlockAchievement:389-401} + 各授予点
 * {@code player.a(kp.xxx)}）——工单 #38。
 */
public final class MiteAchievementGrant {
	private MiteAchievementGrant() {
	}

	/** R196 {@code uf.a(ko)} → {@code WorldInfoShared.unlockAchievement(ko, uf)}。 */
	public static void grant(ServerPlayer player, MiteAchievement achievement) {
		if (achievement == null || !(player.level() instanceof ServerLevel level)) {
			return;
		}

		var previous = player.getAttachedOrElse(MiteAttachments.PLAYER_ACHIEVEMENTS, java.util.List.of());
		if (previous.contains(achievement.statId())) return; // jv:1342-1344
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
				new MiteAchievementUnlockedPayload(achievement.statId())); // jv:1352
		MiteWorldAchievements store = MiteWorldAchievements.of(level);
		if (!store.hasAchievementUnlocked(achievement)) {
			store.unlockAchievement(achievement, player);
			broadcast(level, store, achievement);
		}
		var updated = new java.util.ArrayList<Integer>(previous);
		updated.add(achievement.statId());
		player.setAttached(MiteAttachments.PLAYER_ACHIEVEMENTS, java.util.List.copyOf(updated)); // jv:1356
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
				new MiteAchievementUnlockedPayload(achievement.statId(), false)); // Packet91 stat, no toast
	}

	/** jv.sendAllStatsToClient:454-465; syncClientPlayer:1474. Does not replay unlock notifications. */
	public static void syncPlayerStats(ServerPlayer player) {
		for (int id : player.getAttachedOrElse(MiteAttachments.PLAYER_ACHIEVEMENTS, java.util.List.<Integer>of())) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
					new MiteAchievementUnlockedPayload(id, false));
		}
	}

	/** R196 {@code Packet93WorldAchievement} 广播（{@code WorldInfoShared:394}）。 */
	private static void broadcast(ServerLevel level, MiteWorldAchievements store, MiteAchievement achievement) {
		MiteWorldAchievement record = store.getWorldAchievement(achievement);

		if (record == null) {
			return;
		}

		MiteWorldAchievementPayload payload = new MiteWorldAchievementPayload(record.statId(), record.username(),
				record.day());

		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
		}
	}

	/**
	 * R196 {@code jw:196-205}：在地下世界（{@code isUnderworld()}）破坏 {@code y < 6} 的方块，且任一方向邻接
	 * {@code aqz.mantleOrCore}（mantle/core）→ 授予 {@code kp.portalToNether}。
	 */
	public static void grantPortalToNether(ServerPlayer player, BlockPos pos) {
		if (!(player.level() instanceof ServerLevel level)
				|| !level.dimension().equals(MitePortalContract.UNDERWORLD_KEY) || pos.getY() >= 6) {
			return;
		}

		for (Direction direction : Direction.values()) {
			BlockPos neighbor = pos.relative(direction);
			var state = level.getBlockState(neighbor);

			if (state.is(MiteBlocks.MANTLE) || state.is(MiteBlocks.CORE)) {
				grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 134)); // kp.portalToNether
				return;
			}
		}
	}

	/**
	 * R196 {@code jv.isUnderworldBottomBedrockVisible:491-518} + {@code jv:626-628}：玩家在地下世界、
	 * 脚方块 y ≤ 20 时，每 tick 以 16 格 {@code for_vision} 射线**随机朝向**探测；命中 mantle/core 且
	 * 命中方块 {@code block_hit_y < 5} → 授予 {@code kp.portalToNether}。
	 *
	 * <p>canonical 先对当前 yaw/pitch 各加 {@code Math.random()*181-90}（全局 {@code Math.random()}，
	 * **不在世界 RNG 流内**），再 {@code new Raycast(this, 1.0F, 16.0)} + {@code setForVision(false)} +
	 * {@code performVsBlocksSingle()}。端口映射：
	 * ① 起点 = {@code getEyePosition(1.0F)}；② 方向 = {@code Entity.calculateViewVector(pitch, yaw)}
	 * （与 canonical {@code of.j(1.0F):2245-2249} 逐式等价）；③ 单次
	 * {@link MiteRaycast#tryRaycastVsBlocks}（＝ canonical {@code performVsBlocksSingle}）+ {@code FOR_VISION_STANDARD}。
	 *
	 * <p><b>登记（等价简化）</b>：canonical 在射线前把 {@code raycast_seed_offset} 置为
	 * {@code world.getTimeOfDay()} 并在其后还原；该值仅供 policy 11/15（{@code TERMINATE_*_PERCENT}）的
	 * RNG 分支使用，而 {@code for_vision} 仅含 policy 0/5 ⇒ 端口不设/不还原该偏移，**行为等价**。
	 */
	public static void checkUnderworldBottomBedrockVisible(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)
				|| !level.dimension().equals(MitePortalContract.UNDERWORLD_KEY)
				|| Mth.floor(player.getY() + 1.0E-4) > 20) {
			return;
		}

		float yaw = player.getYRot() + (float) (Math.random() * 181.0 - 90.0);
		float pitch = player.getXRot() + (float) (Math.random() * 181.0 - 90.0);
		Vec3 eye = player.getEyePosition(1.0F);
		Vec3 limit = eye.add(net.minecraft.world.entity.Entity.calculateViewVector(pitch, yaw).scale(16.0));
		MiteRaycastCollision collision = MiteRaycast.tryRaycastVsBlocks(level, eye, limit,
				MiteRaycastPolicies.FOR_VISION_STANDARD, null);

		if (collision == null || collision.entityHit() != null || collision.blockHit() == null
				|| collision.blockHit().getY() >= 5) {
			return;
		}

		var state = level.getBlockState(collision.blockHit());

		if (state.is(MiteBlocks.MANTLE) || state.is(MiteBlocks.CORE)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 134)); // kp.portalToNether
		}
	}

	/**
	 * R196 {@code uf.checkForArmorAchievements:206-248}：四槽护甲材质检查 → `wearLeather` / `wearAllPlateArmor`
	 * / `wearAllAdamantiumPlateArmor`。板甲材质集 = {copper,silver,gold,iron,mithril,adamantium,ancient_metal}
	 * （**不含 rusted_iron**；链甲按 `wh.getArmorMaterial()` 计入其金属材质）。
	 */
	public static void checkArmorAchievements(ServerPlayer player) {
		boolean wearingLeather = false;
		boolean fullSuitPlate = true;
		boolean fullSuitAdamantiumPlate = true;

		for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {
				net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
			String material = armorMaterial(player.getItemBySlot(slot));

			if (material == null) {
				fullSuitPlate = false;
				fullSuitAdamantiumPlate = false;
				continue;
			}

			if ("leather".equals(material)) {
				wearingLeather = true;
			}

			if (!PLATE_MATERIALS.contains(material)) {
				fullSuitPlate = false;
			}

			if (!"adamantium".equals(material)) {
				fullSuitAdamantiumPlate = false;
			}
		}

		if (wearingLeather) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 109)); // kp.wearLeather
		}

		if (fullSuitPlate) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 111)); // kp.wearAllPlateArmor
		}

		if (fullSuitAdamantiumPlate) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 112)); // kp.wearAllAdamantiumPlateArmor
		}
	}

	/** R196 板甲材质集（{@code uf:219-225}）。 */
	private static final java.util.Set<String> PLATE_MATERIALS = java.util.Set.of(
			"copper", "silver", "gold", "iron", "mithril", "adamantium", "ancient_metal");

	/** R196 {@code uf:1698-1708}（{@code uf.k}）：矿车中「首次记录点」缓存。 */
	private static final java.util.WeakHashMap<ServerPlayer, net.minecraft.core.BlockPos> MINECART_ORIGIN =
			new java.util.WeakHashMap<>();

	/**
	 * R196 {@code uf.k(dx,dy,dz):1698-1708}：乘坐矿车（{@code st}）时，若当前位置与首次记录点距离² ≥ 1e6
	 * → {@code kp.q}(11 onARail)。仅 Math.round(sqrt(dx²+dy²+dz²)*100)>0 时记录/检查；无载具时清记录。
	 */
	public static void checkOnARail(ServerPlayer player, double dx, double dy, double dz) {
		int distance = Math.round((float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 100.0F);
		if (distance > 0 && player.getVehicle() instanceof net.minecraft.world.entity.vehicle.minecart.AbstractMinecart) {
			net.minecraft.core.BlockPos pos = player.blockPosition();
			net.minecraft.core.BlockPos origin = MINECART_ORIGIN.get(player);

			if (origin == null) {
				MINECART_ORIGIN.put(player, pos);
			} else if (origin.distSqr(pos) >= 1.0E6) {
				grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 11)); // kp.q onARail
			}
		}
	}

	/** uf.l_:474-475: clear only with no vehicle, including stationary dismounts. */
	public static void clearRailOriginIfUnmounted(ServerPlayer player) {
		if (player.getVehicle() == null) {
			MINECART_ORIGIN.remove(player);
		}
	}

	/** R196 {@code vh.a(uf, ye):20-26}：酿造取走药水（{@code yc.bu}，subtype&gt;0）→ {@code kp.A}(21)。 */
	public static void onPotionTaken(ServerPlayer player, net.minecraft.world.item.ItemStack carried) {
		if (carried.isEmpty()) {
			return;
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getKey(carried.getItem());

		if (id != null && "potion".equals(id.getPath())) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 21)); // kp.A potion
		}
	}

	/**
	 * R196 击杀授予：{@code tj:33} 玩家击杀恶魂 → {@code kp.y}(19 ghast)；
	 * {@code tr:134} 玩家以箭击杀骷髅 → {@code kp.v}(16 snipeSkeleton)。
	 * <b>登记</b>：{@code tr:134} 的箭判定以 {@code source.getDirectEntity() instanceof AbstractArrow} 近似。
	 */
	public static void onKill(ServerPlayer player, net.minecraft.world.entity.LivingEntity victim,
			net.minecraft.world.damagesource.DamageSource source) {
		// R196 uf:1729-1733：击杀实现 `th` 的怪物 → kp.s(killEnemy,13)。
		// `th`（th.java:1 `extends nl` + `canSpawnInShallowWater()`）在 R196 全目录的**显式实现类仅 5 个**：
		// `EntityCubic`（方块系）/ `EntityHellhound` / `sk`（蜘蛛族）/ `tj`（恶魂）/ `tm`（抽象；子类含
		// `EntityAnimalWatcher`·`tf`(爬行者)·`tq`(蠹虫)·`tr`(骷髅)·`tw`(僵尸)）。
		// **GM roll13 04:0x 裁决**：不得使用 `Enemy` 宽判据（会把 `EnderDragon` 与现代独有怪物重新变成过度授予）
		// ⇒ 端口改为**显式白名单**；反向断言（排除项）在 `R196AchievementCheck`，逐类映射表见其 javadoc + 本方法注释。
		if (isR196ThMonster(victim)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 13)); // kp.s killEnemy
		}

		if (victim instanceof net.minecraft.world.entity.monster.Ghast) {
			// canonical tj:22-37（授予就在**恶魂自己的受击回调**里）+ nb:258-265：
			//   if (result.entityWasDestroyed() && damage.isFireballFromPlayer()) ((uf)damage.getResponsibleEntity()).a(kp.y);
			//   isFireballFromPlayer() = `"fireball".equals(this.n()) && this.wasCausedByPlayer()`
			// ⇒ **只有「玩家火球」击杀恶魂**才授予 kp.y(19 ghast)；近战/箭/爆炸/怪物火球击杀**不**授予。
			// （O-184 `tj`：旧端口对 `instanceof Ghast` **无条件**授予，与 canonical 条件不符。）
			if (source.is(net.minecraft.world.damagesource.DamageTypes.FIREBALL)
					&& source.getEntity() instanceof net.minecraft.world.entity.player.Player) {
				grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 19)); // kp.y ghast
			}

			return;
		}

		if (victim instanceof net.minecraft.world.entity.monster.skeleton.AbstractSkeleton skeleton
				&& source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow
				&& source.getEntity() instanceof ServerPlayer shooter
				// canonical tr:129 `&& this.bV() == 0`：**仅普通骷髅（SkeletonType 0）**被远距箭杀才授予。
				// `bV()` = SkeletonType（tr:279 声明 / tr:306 写 NBT "SkeletonType"）：0=普通、1=下界变体（tr:147/160/342）、
				// 2=持棒骷髅（tr:186/194 clubWood）。端口经 MiteSkeletonTypeHolder（R196SkeletonTypeMixin on Mob，
				// 默认 -1 = 未随机化；R196SkeletonEquipmentMixin/R196LongdeadEquipmentMixin 在生成时置 1=下界 / 0|2）。
				// ⇒ 门 = `<= 0`（0 = 普通；-1 = 端口未随机化的骷髅，R196 语义即「普通」⇒ 一并视为普通）。
				&& ((com.mite.content.MiteSkeletonTypeHolder) skeleton).mite$getSkeletonType() <= 0) {
			// canonical tr:122-135（`tr.a(nb)` = 骷髅受击/死亡钩子）：immediate=箭(uh) 且 responsible=玩家(uf) 且
			// `this.bV()==0` 且**水平**距离² >= 2500.0（= 50 格）⇒ 授予 kp.v(16 snipeSkeleton)。
			// 水平距离口径：dx = shooter.x - victim.x、dz = shooter.z - victim.z（y 不参与，与 R196 同）。
			double dx = shooter.getX() - victim.getX();
			double dz = shooter.getZ() - victim.getZ();

			// 登记（未定）：canonical 另有 `this.bV() == 0` 条件；`bV()` 的语义待逐条核（本轮未能定论）。
			if (dx * dx + dz * dz >= 2500.0) {
				grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 16)); // kp.v snipeSkeleton
			}
		}
	}

	/**
	 * R196 {@code jv.b(int):978-1009} 维度切换授予：{@code ar==1&&par1==1}→{@code kp.C}(23 theEnd2)；
	 * {@code ar==0&&par1==1}→{@code kp.B}(22 theEnd)；否则→{@code kp.x}(18 portal)。
	 */
	public static void onDimensionChange(ServerPlayer player, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> from,
			net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> to) {
		boolean fromEnd = net.minecraft.world.level.Level.END.equals(from);
		boolean toEnd = net.minecraft.world.level.Level.END.equals(to);

		if (fromEnd && toEnd) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 23)); // kp.C theEnd2
		} else if (!fromEnd && toEnd) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 22)); // kp.B theEnd
		} else {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 18)); // kp.x portal
		}
	}

	/** 端口护甲物品 → R196 材质名（{@code wh.getArmorMaterial()}）；非护甲/无材质 → null。 */
	private static String armorMaterial(net.minecraft.world.item.ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getKey(stack.getItem());

		if (id == null) {
			return null;
		}

		String path = id.getPath();

		if (!(path.endsWith("_helmet") || path.endsWith("_chestplate") || path.endsWith("_leggings")
				|| path.endsWith("_boots"))) {
			return null;
		}

		if (path.startsWith("leather_")) {
			return "leather";
		}

		if (path.startsWith("golden_")) {
			return "gold";
		}

		if (path.startsWith("iron_") || path.startsWith("chainmail_")) {
			return "iron";
		}

		for (String material : PLATE_MATERIALS) {
			if (path.startsWith(material + "_")) {
				return material;
			}
		}

		if (path.startsWith("rusted_iron_")) {
			return "rusted_iron";
		}

		return null;
	}

	/**
	 * R196 {@code ItemEntity.b_(uf):528-572}（`ss`）拾取授予：log→{@code kp.g}(mineWood)、
	 * leather→{@code kp.t}(killCow)、diamond→{@code kp.w}、emerald→{@code kp.emeralds}、
	 * blaze_rod→{@code kp.z}、stick→{@code kp.stickPicker}、wheat_seeds→{@code kp.seeds}、
	 * 任一 {@code *_nugget}→{@code kp.nuggets}。
	 *
	 * <p><b>登记</b>：{@code yc.wormRaw} 亦归 {@code kp.seeds}（**worm 已从端口移除** ⇒ 无对象，保留登记）；
	 * {@code yc.blueberries} **已按 {@code ss:556-558} 接上**（端口 id = {@code mite:blueberries}，由 `MiteFoods` 注册）；
	 * 村庄条件按 {@code ss:574-587} 写共享存储；客户端广播仍待补齐。
	 */
	public static void onPickup(ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getKey(stack.getItem());

		if (id == null) {
			return;
		}

		String path = id.getPath();

		if (path.endsWith("_log")) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 1)); // kp.g mineWood
		} else if (path.endsWith("_nugget")) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 107)); // kp.nuggets
		} else {
			switch (path) {
				case "leather" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 14)); // kp.t killCow
				case "diamond" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 17)); // kp.w diamonds
				case "emerald" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 127)); // kp.emeralds
				case "blaze_rod" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 20)); // kp.z blazeRod
				case "wheat_seeds", "blueberries" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 100)); // kp.seeds（canonical ss:556-558：yc.U || yc.blueberries || yc.wormRaw）
				case "stick" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 102)); // kp.stickPicker
				default -> {
				}
			}
		}
		// ss:574-587: independent checks after pickup achievements.
		int villageCondition = switch (path) {
			case "wheat" -> 1;
			case "carrot" -> 2;
			case "potato" -> 4;
			case "onion" -> 8;
			default -> 0;
		};
		if (villageCondition != 0) {
			MiteWorldInfoData.of(player.level()).fullfillVillageCondition(villageCondition,
					(net.minecraft.server.level.ServerLevel) player.level());
		}
	}

	/**
	 * R196 `th`（怪物标记接口）的端口**显式白名单**（GM roll13 04:0x 裁决：禁用 `Enemy` 宽判据）。
	 *
	 * <p>逐类映射（R196 类 → 端口类；**为何属/不属**）：
	 * <table>
	 * <tr><th>R196（th 实现者/子类）</th><th>端口</th><th>判定</th></tr>
	 * <tr><td>`tm` → `tw`（僵尸族）</td><td>`Zombie`（+Husk/Drowned/ZombieVillager 子类）</td><td>属</td></tr>
	 * <tr><td>`tm` → `tr`（骷髅族）</td><td>`Skeleton`</td><td>属（**不含** `AbstractSkeleton` 的现代独有子类 wither_skeleton/stray ⇒ R196 无对应）</td></tr>
	 * <tr><td>`tm` → `tf`（爬行者）</td><td>`Creeper`</td><td>属</td></tr>
	 * <tr><td>`tm` → `tq`（蠹虫）</td><td>`Silverfish`</td><td>属</td></tr>
	 * <tr><td>`sk`（蜘蛛族）</td><td>`Spider`（+CaveSpider 子类）/ MITE 四蜘蛛</td><td>属</td></tr>
	 * <tr><td>`tj`（恶魂）</td><td>`Ghast`</td><td>属</td></tr>
	 * <tr><td>`EntityCubic`（方块系）</td><td>`Slime`/`MagmaCube` ＋ MITE 五方块怪</td><td>属</td></tr>
	 * <tr><td>`EntityHellhound`</td><td>`MiteHellhound`（端口基类 Wolf，非 Enemy）</td><td>属（显式列入）</td></tr>
	 * <tr><td>`tm`/`EntityAnimalWatcher` 等其余子类</td><td>MITE 自建怪物 20 类（见下）</td><td>属（逐类显式列入）</td></tr>
	 * <tr><td>`tg`（末影人）</td><td>`Enderman`/`MiteShadow` 之外的 vanilla Enderman</td><td>**不属**（R196 `tg` 不实现 th）⇒ 不列</td></tr>
	 * <tr><td>—（R196 无）</td><td>`EnderDragon`/`Endermite`/`Phantom`/`Warden`/`Breeze`/piglin 族/`Bat`/`Wolf`/`IronGolem`</td><td>**不属**（现代独有或 R196 非 th）⇒ 不列（旧实现 `Enemy` 曾把 EnderDragon 过度授予）</td></tr>
	 * </table>
	 * <b>容差登记</b>：若某现代独有怪物**确实**可在端口世界遭遇且 R196 无对应，则不授（保守 = 不漏授 R196 行为）；
	 * 反向（R196 有 th 而端口类未列入）目前不存在——白名单已覆盖 canonical 全部 5 个实现者的子类树。
	 */
	// 2026-10-16 roll14（GM §2 建议「让本判定 delegate 到 MiteEntityIdentity.isR196Tr」）——**结论：不可合并**：
	// 本判定 = R196 **`th`** 族（`th.java:1 interface th extends nl`；实现者 EntityCubic/EntityHellhound/sk/tj/**tm**，
	// `tm`=Monster 基类 ⇒ 覆盖**全部怪物**）；`tr`（骷髅族）= `Skeleton` 仅其一子集 ⇒ **`th` ⊋ `tr`**。
	// 二者语义不同，delegate/合并会改变授予面 ⇒ 保持双真源 + 本说明（见 MiteEntityIdentity.isR196Tr 的同向注记）。
	private static boolean isR196ThMonster(net.minecraft.world.entity.LivingEntity victim) {
		return victim instanceof net.minecraft.world.entity.monster.zombie.Zombie
				|| victim instanceof net.minecraft.world.entity.monster.skeleton.Skeleton
				|| victim instanceof net.minecraft.world.entity.monster.Creeper
				|| victim instanceof net.minecraft.world.entity.monster.Silverfish
				|| victim instanceof net.minecraft.world.entity.monster.spider.Spider
				|| victim instanceof net.minecraft.world.entity.monster.Ghast
				|| victim instanceof net.minecraft.world.entity.monster.cubemob.Slime
				|| victim instanceof com.mite.content.MiteDemonSpider
				|| victim instanceof com.mite.content.MiteWoodSpider
				|| victim instanceof com.mite.content.MiteBlackWidow
				|| victim instanceof com.mite.content.MitePhaseSpider
				|| victim instanceof com.mite.content.MiteGelatinousCube
				|| victim instanceof com.mite.content.MiteJelly
				|| victim instanceof com.mite.content.MiteOoze
				|| victim instanceof com.mite.content.MitePudding
				|| victim instanceof com.mite.content.MiteBlob
				|| victim instanceof com.mite.content.MiteHellhound
				|| victim instanceof com.mite.content.MiteGhoul
				|| victim instanceof com.mite.content.MiteWight
				|| victim instanceof com.mite.content.MiteShadow
				|| victim instanceof com.mite.content.MiteInvisibleStalker
				|| victim instanceof com.mite.content.MiteFireElemental
				|| victim instanceof com.mite.content.MiteEarthElemental
				|| victim instanceof com.mite.content.MiteClayGolem
				|| victim instanceof com.mite.content.MiteRevenant
				|| victim instanceof com.mite.content.MiteLongdead
				|| victim instanceof com.mite.content.MiteLongdeadGuardian
				|| victim instanceof com.mite.content.MiteSkeletonLord
				|| victim instanceof com.mite.content.MiteAncientSkeletonLord
				|| victim instanceof com.mite.content.MiteInfernalCreeper
				|| victim instanceof com.mite.content.MiteNetherspawn
				|| victim instanceof com.mite.content.MiteCopperspine
				|| victim instanceof com.mite.content.MiteHoarySilverfish;
	}

	/**
	 * R196 {@code jv:818-821}：主世界且距世界出生点距离² ∈ [1e8, 4e8) → {@code kp.explorer}（119）。
	 * {@code nn.getDistanceSqToWorldSpawnPoint(false)}：整数共享出生点 X/Z，忽略 Y。
	 */
	public static void checkExplorer(ServerPlayer player) {
		if (!player.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
			return;
		}

		net.minecraft.core.BlockPos spawn = ((net.minecraft.server.level.ServerLevel) player.level())
				.getRespawnData().pos();
		double dx = player.getX() - spawn.getX();
		double dz = player.getZ() - spawn.getZ();
		double distanceSq = dx * dx + dz * dz;

		if (distanceSq >= 1.0E8 && distanceSq < 4.0E8) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 119)); // kp.explorer
		}
	}

	/**
	 * R196 {@code wd.b(ye):35-60+}（合成结果取走授予）。
	 * 黏土/硬化黏土熔炉（{@code aok.isOven()}）→ {@code kp.buildOven}(113)；圆石熔炉→{@code kp.j}(4)；
	 * 黑曜石熔炉→{@code kp.obsidianFurnace}(128)；地狱岩熔炉→{@code kp.netherrackFurnace}(130)；
	 * 工具台（金属材质→{@code kp.betterTools}(135)，否则→{@code kp.h}(2)）；火把→{@code kp.buildTorches}(115)；锄/鹤嘴锄→{@code kp.l}(6)。
	 *
	 * <p><b>登记</b>：R196 镐铜/银/铁排除门（{@code wd:51}）与 {@code yc.bb}(蛋糕) 等后续分支未接；工具台以端口 id 前缀近似。
	 */
	public static void onCraft(ServerPlayer player, net.minecraft.world.item.ItemStack output) {
		if (output.isEmpty()) {
			return;
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getKey(output.getItem());

		if (id == null) {
			return;
		}

		String path = id.getPath();

		if (path.startsWith("furnace_")) {
			switch (path) {
				case "furnace_clay", "furnace_hardened_clay" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 113));
				case "furnace_cobblestone" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 4));
				case "furnace_obsidian" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 128));
				case "furnace_netherrack" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 130));
				default -> {
				}
			}
			return;
		}

		if (path.startsWith("tool_table_") || "crafting_table".equals(path)) {
			boolean metal = path.startsWith("tool_table_copper") || path.startsWith("tool_table_silver")
					|| path.startsWith("tool_table_gold") || path.startsWith("tool_table_iron")
					|| path.startsWith("tool_table_mithril") || path.startsWith("tool_table_adamantium");
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + (metal ? 135 : 2)));
			return;
		}

		if ("torch".equals(path)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 115));
			return;
		}

		if (path.endsWith("_hoe") || path.endsWith("_mattock")) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 6));
			return;
		}

		// —— R196 wd.b(ye):51-100 合成结果成就链其余分支（#38 余项；顺序逐条对齐）——
		com.mite.content.MiteToolStats.Tool tool = com.mite.content.MiteToolStats.of(output);
		String type = tool == null ? "" : tool.type();

		// wd:51/94-99：铜/银/金镐（yc.pickaxeCopper/pickaxeSilver/K）→ 走 else 支路 kp.i(3) buildPickaxe
		// （canonical 附带锦标赛 pickaxe 校验；#42 禁移植 → 略）。
		if ("pickaxe".equals(type) && ("copper_pickaxe".equals(path) || "silver_pickaxe".equals(path)
				|| "golden_pickaxe".equals(path) || "gold_pickaxe".equals(path))) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 3)); // kp.i
			return;
		}

		// wd:52-57：石熔炉 / 黑曜石熔炉 / 地狱岩熔炉（端口 furnace_* 已在上方处理；补原版 id）。
		if ("furnace".equals(path)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 4)); // kp.j buildFurnace
			return;
		}

		// wd:60-61：蛋糕（yc.bb）→ kp.n(8) bakeCake
		if ("cake".equals(path)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 8));
			return;
		}

		// wd:62-70：工具对黑曜石（aqz.au）有效 → kp.o(9) buildBetterPickaxe；对秘银块有效再 → kp.crystalBreaker(133)。
		if (tool != null
				&& com.mite.content.MiteToolStats.isEffective(tool,
						net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState())) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 9));
			// wd:64-65 / als:271-272: world-shared progress, independent of
			// whether this player already earned the achievement.
			MiteWorldInfoData.of(player.level()).fullfillVillageCondition(16,
					(net.minecraft.server.level.ServerLevel) player.level());

			net.minecraft.world.level.block.Block mithrilBlock = MiteBlocks.METAL_BLOCKS.get("mithril_block");

			if (mithrilBlock != null && com.mite.content.MiteToolStats.isEffective(tool, mithrilBlock.defaultBlockState())) {
				grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 133)); // kp.crystalBreaker
			}

			return;
		}

		// wd:71-72：燧石短柄斧 / 燧石小刀（yc.hatchetFlint / knifeFlint）→ kp.cuttingEdge(103)
		if ("flint_hatchet".equals(path) || "flint_knife".equals(path)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 103));
			return;
		}

		// wd:73-74：木大棒（yc.clubWood）→ kp.buildClub(104)
		if (id.getNamespace().equals("mite") && "wood_club".equals(path)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 104));
			return;
		}

		// wd:75-76：ya（斧/战斧）且非短柄斧 → kp.buildAxe(105)
		if ("axe".equals(type) || "battleaxe".equals(type)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 105));
			return;
		}

		// wd:77-78：附魔台（aqz.bJ / enchantmentTableEmerald）→ kp.D(24) enchantments
		if ("enchanting_table".equals(path) || path.contains("enchantment_table")) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 24));
			return;
		}

		// wd:79-80：书架（aqz.as）→ kp.F(26) bookcase
		if ("bookshelf".equals(path)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 26));
			return;
		}

		// wd:81-82：锹（ItemShovel 且非鹤嘴锄）→ kp.buildShovel(106)
		if ("shovel".equals(type)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 106));
			return;
		}

		// wd:83-84：镰刀 → kp.buildScythe(108)
		if ("scythe".equals(type)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 108));
			return;
		}

		// wd:85-86：锁甲（wh.isChainMail）→ kp.buildChainMail(110)。
		// 端口有两条链甲身份：① `mite:<material>_<piece>_chain`（MiteArmor:152-163 独立注册，
		// 对应 canonical wh:32-34 耐久不乘 2）；② `minecraft:chainmail_*`（R196 铁链甲 yc:47-50 的原版
		// 承载，见 MiteContentRemoval.PORT_REQUIRED_ITEMS:101-102）。canonical wh.isChainMail 对两者都成立，
		// 因此 ② 也必须命中；旧实现只判 `_chain` 后缀，漏掉全部原版链甲。
		if ((path.endsWith("_chain") || path.startsWith("chainmail_"))
				&& (path.contains("helmet") || path.contains("chestplate")
						|| path.contains("leggings") || path.contains("boots"))) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 110));
			return;
		}

		// wd:87-88：鱼竿（xv）→ kp.fishingRod(122)
		if (path.endsWith("_fishing_rod") || "fishing_rod".equals(path)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 122));
			return;
		}

		// wd:89-90：面粉（yc.flour）→ kp.flour(126)
		if ("flour".equals(path)) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 126));
			return;
		}

		// wd:91-92：碗装沙拉 / 汤 / 炖（ItemBowl）→ kp.fineDining(132)
		if ("salad".equals(path) || path.endsWith("_soup") || path.endsWith("_stew")) {
			grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 132));
		}
	}

	/**
	 * R196 {@code xl:108-110}（白染料/骨粉成功施肥后，命中位置为作物 {@code anr} → {@code kp.plantDoctor}(123)）。
	 * 由 {@link com.mite.mixin.BoneMealItemMixin} 在 {@code BoneMealItem.useOn} 成功后调用。
	 */
	public static void grantPlantDoctor(ServerPlayer player) {
		grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 123)); // kp.plantDoctor
	}

	/**
	 * R196 {@code uf:1250-1251}（玩家近战攻击伤害 ≥18 → {@code kp.E}(30) overkill）。
	 * 端口挂在 {@code LivingEntity.hurtServer} HEAD，仅当**直接造成伤害者**为玩家（近战；排除弹射物 owner）。
	 */
	public static void onDealDamage(ServerPlayer attacker, float amount) {
		if (amount >= 18.0F) {
			grant(attacker, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 30)); // kp.E overkill
		}
	}

	/**
	 * R196 {@code jv:823-843}（每 10 tick、乘船时，脚下 17×17×4 全为水 → {@code kp.seaworthy}(118)）。
	 * 登记：{@code ac % 10}（带偏移 tick）以 {@code tickCount % 10} 近似；船以现代 {@code Boat}；水材质以 {@code Blocks.WATER}。
	 */
	public static void checkSeaworthy(ServerPlayer player) {
		if (player.tickCount % 10 != 0 || !(player.getVehicle() instanceof net.minecraft.world.entity.vehicle.boat.Boat)) {
			return;
		}

		if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)) {
			return;
		}

		int x = player.getBlockX();
		int y = player.getBlockY();
		int z = player.getBlockZ();

		for (int dy = -4; dy <= -1; dy++) {
			for (int dx = -8; dx <= 8; dx++) {
				for (int dz = -8; dz <= 8; dz++) {
					if (!level.getBlockState(new net.minecraft.core.BlockPos(x + dx, y + dy, z + dz))
							.is(net.minecraft.world.level.block.Blocks.WATER)) {
						return;
					}
				}
			}
		}

		grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 118)); // kp.seaworthy
	}

	/**
	 * R196 {@code vq.b(ye):21-33}（熔炼结果取走授予）：iron_ingot→{@code kp.k}(5 acquireIron)、
	 * cooked_cod/fish_large_cooked→{@code kp.p}(10 cookFish)、bread→{@code kp.m}(7 makeBread)、
	 * mithril_ingot→{@code kp.mithrilIngot}(129)、adamantium_ingot→{@code kp.adamantiumIngot}(131)。
	 */
	public static void onSmelt(ServerPlayer player, net.minecraft.world.item.ItemStack output) {
		if (output.isEmpty()) {
			return;
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getKey(output.getItem());

		if (id == null) {
			return;
		}

		switch (id.getPath()) {
			case "iron_ingot" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 5)); // kp.k
			case "cooked_cod", "fish_large_cooked" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 10)); // kp.p
			case "bread" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 7)); // kp.m
			case "mithril_ingot" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 129)); // kp.mithrilIngot
			case "adamantium_ingot" -> grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 131)); // kp.adamantiumIngot
			default -> {
			}
		}
	}
}

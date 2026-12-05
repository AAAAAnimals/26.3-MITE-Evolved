package com.mite.content;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 爆炸对**掉落物（EntityItem）**的完整处理链。
 *
 * <p>canonical 依据（{@code reference/MITE-R196-verified-src/ss.java}）：</p>
 * <ul>
 *   <li>{@code ss.java:655-750 handleExplosion(abr)} —— 掉落物在爆炸里的分支：</li>
 *   <li>{@code ss.java:656} 先 {@code applyExplosionMotion(explosion)}；</li>
 *   <li>{@code ss.java:657-659} {@code isImmuneToExplosion()} 为真 ⇒ 只给速度、保留物品；</li>
 *   <li>{@code ss.java:661-669} 空物品栈/空物品 ⇒ {@code return false}（不消费，交回通用路径）；</li>
 *   <li>{@code ss.java:671-674} 力 = {@code calcExplosionForce(blocks, distSq)}，
 *       其中 {@code distSq} 用 {@code dy * 0.5} 的斜距；</li>
 *   <li>{@code ss.java:675-704} 方块物品（{@code item.cv < 256}）：方块解析失败 ⇒ false；
 *       重算 {@code distSq}（这次用**完整 dy**，clamp 1.0）；{@code force * 2 < 方块抗爆} ⇒ 保留；
 *       metadata 非法则取 0..15 中第一个合法值；最后 {@code count} 次 {@code dropBlockAsEntityItem}；</li>
 *   <li>{@code ss.java:705-713} 非方块物品：耐久物品（{@code stack.g()}）⇒ {@code attackEntityFrom(爆炸伤害, force*64)}
 *       → {@code ss.java:391-414}；{@code force < 0.2F} ⇒ 保留；</li>
 *   <li>{@code ss.java:715-727} 床物品（{@code yc.bc}）/木门物品（{@code yc.ax}）⇒ 掉落**床方块**
 *       （{@code aqz.X} = {@code anb("bed")}，{@code aqz.java:60}）后销毁；</li>
 *   <li>{@code ss.java:729-744} 燧石→{@code chipFlint}、绿宝石→{@code shardEmerald}、钻石→{@code shardDiamond}：
 *       逐个 {@code new ss(...).applyExplosionMotion(explosion)} 后入世界；</li>
 *   <li>{@code ss.java:747-749} 统一 {@code this.x()}（标记死亡）+ {@code tryRemoveFromWorldUniques()}。</li>
 *   <li>{@code ss.java:752-754} {@code calcExplosionForce(size, distSq) = size / distSq^0.75}；</li>
 *   <li>{@code ss.java:756-775} {@code applyExplosionMotion}：速度 x/z = {@code d * force * 0.175F}、
 *       y = {@code 0.4F * sqrt(size / distSq^0.75)}，三项再各乘 {@code 0.8F + nextFloat() * 0.4F}
 *       —— <b>3 次 {@code nextFloat} 抽在实体自己的 {@code Random ab}（{@code nn.java:54/104}）上，
 *       不是世界随机</b>（见 {@link MiteR196EntityRandom}）；末了置 {@code send_position_update_immediately}。</li>
 * </ul>
 *
 * <p>随机账本（判 SAME 的硬门槛）：<b>每个受波及掉落物在运动阶段固定 3 次 {@code nextFloat}
 * （实体自身 Random）</b>；方块物品的 {@code dropBlockAsEntityItem} 另用世界随机取掉落位置
 * （端口由 {@code Block.dropResources} + {@code MiteExplosionDropContext} 的速度上下文承载）；
 * 碎片/床分支每次新建的实体各自再抽 3 次（新实体自己的 Random）。canonical 在本链**不产生任何粒子**。</p>
 *
 * <p>端口差异（knownDifferences，见回执 results-051）：</p>
 * <ul>
 *   <li>26.3 无 metadata：{@code ss:690-698} 的「非法 metadata 回退 0..15」不适用，方块物品一律用
 *       {@code BlockItem} 的默认方块状态；</li>
 *   <li>{@code ss:640-650} 的免疫门按 canonical 实际物品 ID 与完整材质清单处理；
 *       未登记/冲突数据诊断后不判免疫；{@code ItemNugget/ItemIngot} 的旧后缀适配仍待全类表核验；</li>
 *   <li>注册 cG 抗性只接入已核 infested/作物/台阶/楼梯模型；其它方块明确保留旧采掘硬度路径并诊断，
 *       不据此宣称全抗性链已闭合；</li>
 *   <li>{@code ss:410} 的 {@code this.d = 5 * remaining/max}（拾取延迟/寿命重算）未移植；</li>
 *   <li>{@code ss:371-373} 的 {@code yc.bU} 爆炸免疫物品、{@code ss:404-406} 的 MITE 品质/护甲缩放未移植。</li>
 * </ul>
 */
public final class MiteItemExplosion {
	/** canonical {@code ss.java:752-754}。 */
	private static float calcExplosionForce(float explosionSize, double distanceSq) {
		return (float) (explosionSize / Math.pow(distanceSq, 0.75));
	}

	/** canonical {@code ss.java:756-775 applyExplosionMotion}：3 次实体随机。 */
	public static void applyMotion(ItemEntity item, double centerX, double centerY, double centerZ, float explosionSize) {
		double dx = item.getX() - centerX;
		double dy = item.getY() - centerY;
		double dz = item.getZ() - centerZ;
		double distanceSq = dx * dx + (dy * 0.5) * (dy * 0.5) + dz * dz;
		if (distanceSq < 1.0) {
			distanceSq = 1.0;
		}

		float force = calcExplosionForce(explosionSize, distanceSq);
		double motionX = dx * force * 0.175F;
		double motionY = 0.4F * Math.sqrt(explosionSize / Math.pow(distanceSq, 0.75));
		double motionZ = dz * force * 0.175F;
		Random random = MiteR196EntityRandom.of(item);
		motionX = motionX * (0.8F + random.nextFloat() * 0.4F);
		motionY = motionY * (0.8F + random.nextFloat() * 0.4F);
		motionZ = motionZ * (0.8F + random.nextFloat() * 0.4F);
		item.setDeltaMovement(motionX, motionY, motionZ);
		// canonical ss.java:773 send_position_update_immediately = true；26.3 由速度变化触发同步。
	}

	/**
	 * canonical {@code ss.java:655-750}。返回 {@code true} 表示「本链已消费该掉落物」（canonical
	 * {@code handleExplosion} 返回值语义）；{@code false} 对应 canonical 交回通用路径的三个分支。
	 */
	public static boolean apply(ItemEntity item, ServerLevel level, Entity source,
			double centerX, double centerY, double centerZ, float explosionSize) {
		// ss.java:656 —— 先给速度（3 次实体随机），免疫与否都做。
		applyMotion(item, centerX, centerY, centerZ, explosionSize);

		// ss.java:657-659.
		ItemStack stack = item.getItem();
		if (item.isRemoved()) {
			return true;
		}

		if (isImmuneToExplosion(stack)) {
			return true;
		}

		// ss.java:661-669.
		if (stack.isEmpty()) {
			return false;
		}

		Item plainItem = stack.getItem();
		double dx = item.getX() - centerX;
		double dy = item.getY() - centerY;
		double dz = item.getZ() - centerZ;
		// ss.java:674 uses the raw half-height distance here, including the zero/infinity boundary.
		// Only applyExplosionMotion (ss:760-764) clamps this distance; the damage force does not.
		double distanceSq = dx * dx + (dy * 0.5) * (dy * 0.5) + dz * dz;
		float explosionForce = calcExplosionForce(explosionSize, distanceSq);
		BlockPos pos = item.blockPosition();
		if (plainItem instanceof BlockItem blockItem && !isBedOrDoorItem(stack)) {
			// ss.java:675-704：方块物品 —— 22 抗爆门 → count 次掉落。
			BlockState state = blockItem.getBlock().defaultBlockState();
			double fullDistanceSq = dx * dx + dy * dy + dz * dz;
			if (fullDistanceSq < 1.0) {
				fullDistanceSq = 1.0;
			}

			// ss.java:681-684 computes/clamps full distance but never reassigns explosion_force.
			// Preserve that dead calculation without changing the resistance gate's half-height force.
			float resistance;
			if (source instanceof net.minecraft.world.entity.vehicle.minecart.MinecartTNT
					&& blockItem.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock) {
				resistance = Float.MAX_VALUE;
			} else {
				Float registered = MiteStartingBlockHardness.auditedRegisteredExplosionResistance(blockItem.getBlock());
				if (registered != null) {
					resistance = registered;
				} else {
					// Not audited as cG: retain the preexisting mining-speed path explicitly as PARTIAL.
					// Do not invent a zero or substitute the host's unrelated blast resistance.
					reportUnknown("registered explosion resistance " + blockItem.getBlock() + " (legacy mining fallback)");
					resistance = state.getDestroySpeed(level, pos);
				}
			}
			if (explosionForce * 2.0F < resistance) {
				return true;
			}

			for (int i = 0; i < stack.getCount(); i++) {
				dropExplodedResources(state, level, pos, source);
			}
		} else {
			// ss.java:705-713：耐久物品吃 force*64 伤害（canonical ss.java:391-414 的耐久折减）。
			if (stack.isDamageableItem()) {
                if (MiteItemEntityDurability.apply(level, item, explosionForce * 64.0F)) item.discard();
                return true;
            }

			if (explosionForce < 0.2F) {
				return true;
			}

			// ss.java:715-727：床/木门物品 ⇒ 掉落床方块（aqz.X = anb("bed")，aqz.java:60）。
			if (isBedOrDoorItem(stack)) {
				// ss:723 uses bed metadata zero for both canonical bed and wooden-door items.
                dropExplodedResources(Blocks.BED.red().defaultBlockState(), level, pos, source);
				item.discard();
				return true;
			}

			// ss.java:729-744：燧石/绿宝石/钻石 ⇒ 碎片物品，逐个新建实体并各自 applyExplosionMotion。
			Item shard = shardFor(stack);
			if (shard != null) {
				for (int i = 0; i < stack.getCount(); i++) {
					ItemEntity spawned = new ItemEntity(level, item.getX(), item.getY(), item.getZ(),
							new ItemStack(shard));
					applyMotion(spawned, centerX, centerY, centerZ, explosionSize);
					level.addFreshEntity(spawned);
				}
			}
		}

		// ss.java:747-749.
		item.discard();
		return true;
	}

	/** canonical ss:640-652: ye.d is the actual item id; ye.g means damageable, not already damaged. */
	private static boolean isImmuneToExplosion(ItemStack stack) {
		if (stack.isEmpty()) return false;
		Integer itemId = canonicalItemId(stack.getItem());
		if (itemId == null || itemId < 256 || stack.isDamageableItem()) return false;
		return isCompletelyMetal(stack) || isNuggetOrIngot(stack) || stack.is(Items.REDSTONE);
	}

	private static final java.util.Set<String> METALS = java.util.Set.of(
			"rusted_iron", "copper", "silver", "gold", "iron", "ancient_metal", "mithril", "adamantium");
	private static final java.util.Set<String> REPORTED_UNKNOWN = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static volatile java.util.Map<String, Integer> canonicalItemIds;

	/** yc:575-576 adds 256 to an item constructor offset; block rows already use the actual shared id. */
	private static Integer canonicalItemId(Item item) {
		String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
		Integer value = canonicalItemIds().get(id);
		if (value == null) reportUnknown("item id " + id);
		return value;
	}

	private static java.util.Map<String, Integer> canonicalItemIds() {
		java.util.Map<String, Integer> cached = canonicalItemIds;
		if (cached != null) return cached;
		synchronized (MiteItemExplosion.class) {
			if (canonicalItemIds != null) return canonicalItemIds;
			java.util.Map<String, Integer> ids = new java.util.HashMap<>();
			java.util.Set<String> ambiguous = new java.util.HashSet<>();
			try (var in = MiteItemExplosion.class.getResourceAsStream("/data/mite/reference/port_to_r196_ids.tsv")) {
				if (in == null) {
					reportUnknown("missing port_to_r196_ids.tsv");
				} else {
					for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
						if (line.isBlank() || line.startsWith("#")) continue;
						String[] cells = line.strip().split("\t", -1);
						if (cells.length < 3) continue;
						String kind = cells[1].trim();
						if (!"item".equals(kind) && !"block".equals(kind)) continue;
						try {
							int value = Integer.parseInt(cells[2].trim()) + ("item".equals(kind) ? 256 : 0);
							String id = cells[0].trim();
							Integer previous = ids.putIfAbsent(id, value);
							if (previous != null && previous != value) ambiguous.add(id);
						} catch (NumberFormatException exception) {
							reportUnknown("invalid item id row " + cells[0]);
						}
					}
				}
			} catch (java.io.IOException exception) {
				reportUnknown("unreadable port_to_r196_ids.tsv: " + exception.getMessage());
			}
			for (String id : ambiguous) {
				ids.remove(id);
				reportUnknown("ambiguous item id " + id);
			}
			canonicalItemIds = java.util.Map.copyOf(ids);
			return canonicalItemIds;
		}
	}

	private static void reportUnknown(String key) {
		if (REPORTED_UNKNOWN.add(key)) com.mite.MiteMod.LOGGER.warn("[MITE] item explosion canonical data unknown: {}", key);
	}

	/** yc:1172-1185: an empty material list is not metal; every listed material must satisfy akc.isMetal. */
	private static boolean isCompletelyMetal(ItemStack stack) {
		var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
		java.util.List<String> materials = MiteItemDissolve.portMaterials(id);
		if (materials.isEmpty()) {
			reportUnknown("materials " + id);
			return false;
		}
		for (String material : materials) if (!METALS.contains(material)) return false;
		return true;
	}

	/** canonical {@code ss.java:647} 的 {@code ItemNugget || ItemIngot}；26.3 以注册名后缀近似。 */
	private static boolean isNuggetOrIngot(ItemStack stack) {
		String path = stack.getItem().toString();
		return path.endsWith("_nugget") || path.endsWith("_ingot");
	}

	/** canonical {@code ss.java:716-720}：{@code yc.bc}（床）/ {@code yc.ax}（木门）两件方块物品。 */
	private static boolean isBedOrDoorItem(ItemStack stack) {
		String path = stack.getItem().toString();
		return stack.is(Items.BED.red()) || stack.is(Items.OAK_DOOR);
	}

	/** canonical {@code ss.java:729-737}：燧石/绿宝石/钻石 → 三件碎片物品（{@code ss.java:730-734}）。 */
	private static Item shardFor(ItemStack stack) {
		if (stack.is(Items.FLINT)) {
			return MiteMisc.ITEMS.get("flint_shard");
		}

		if (stack.is(Items.EMERALD)) {
			return MiteMisc.ITEMS.get("emerald_shard");
		}

		if (stack.is(Items.DIAMOND)) {
			return MiteMisc.ITEMS.get("diamond_shard");
		}

		return null;
	}

    /** ss:700-703/723: reevaluation carries setExploded, including nested drops. */
    private static void dropExplodedResources(BlockState state, ServerLevel level, BlockPos pos, Entity source) {
        MiteExplosionDropContext.enter();
        try {
            Block.dropResources(state, level, pos, null, source, ItemStack.EMPTY);
        } finally {
            MiteExplosionDropContext.exit();
        }
    }

	private MiteItemExplosion() {
	}
}


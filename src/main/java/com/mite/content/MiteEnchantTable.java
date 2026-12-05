package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * R196 附魔台（{@code vm extends uy} = ContainerEnchantment）的公式层。
 *
 * <ul>
 *   <li>{@code vm.getNumAccessibleBookshelves:52-127}——书架可达性矩阵 → 计数（{@code aqz.as}=书架）；</li>
 *   <li>{@code vm.calcEnchantmentLevelsForSlot:267-290}——{@code power=(1+书架≤24)×(绿宝石台2/钻石台4)}，
 *       {@code levels=getEnchantmentLevelsAlteredByItemEnchantability(power, 附魔能力)}，
 *       {@code fraction=(1+slot)/3}（slot&lt;2 再加 {@code (rand.nextFloat()-0.5)×0.2}），{@code max(round(levels×fraction),1)}；</li>
 *   <li>{@code aaw.getEnchantmentLevelsAlteredByItemEnchantability:223-248}——附魔能力折减；</li>
 *   <li>{@code aau.getExperienceCost:94-96 = levels×100}（见 {@link MiteEnchantments#experienceCost}）。</li>
 * </ul>
 *
 * <p>近似登记：R196 {@code isAirOrPassableBlock(...,false)} 现代以 {@code !isSolidRender()} 近似。
 *
 * <p><b>接线已完成</b>（本类只提供公式，不含调用点）：
 * <ul>
 *   <li>选项生成 → {@code com.mite.mixin.MiteEnchantMenuMixin} 的 {@code slotsChanged}
 *       （canonical {@code vm.a(mo):130-150}）；</li>
 *   <li>扣费 → 同 mixin 的 {@code clickMenuButton}（canonical {@code vm.a(uf,int):152-199}，
 *       经验点 = {@link MiteEnchantments#experienceCost}）；</li>
 *   <li>附魔选择（{@code aaw.b}）→ {@link MiteEnchantSelection}；</li>
 *   <li>单槽 UI → 同 mixin 构造期移除槽 1（R196 {@code vm} 只有 1 个输入槽）。</li>
 * </ul>
 */
public final class MiteEnchantTable {
	private MiteEnchantTable() {
	}

	/** R196 {@code yc.c()}：物品附魔能力（现代 ENCHANTABLE 组件；端口仅在 &gt;0 时设置）。 */
	public static int enchantability(ItemStack stack) {
		Enchantable enchantable = stack.get(DataComponents.ENCHANTABLE);
		return enchantable == null ? 0 : enchantable.value();
	}

	/** Old disenchant output explicitly removed a component that normally stores enchantments. */
	public static boolean needsLegacyDisenchantRepair(ItemStack stack) {
		var stored = stack.getPrototype().get(DataComponents.ENCHANTMENTS);
		var defaultEnchantable = stack.getPrototype().get(DataComponents.ENCHANTABLE);
		return stored != null && stored.isEmpty() && defaultEnchantable != null && defaultEnchantable.value() > 0
				&& enchantability(stack) > 0 && !stack.has(DataComponents.ENCHANTMENTS);
	}

	/** R196 {@code aaw.getEnchantmentLevelsAlteredByItemEnchantability:223-248}。 */
	public static int alteredByItemEnchantability(int enchantmentLevels, int itemEnchantability) {
		if (itemEnchantability < 1) {
			return 0;
		}

		if (enchantmentLevels <= itemEnchantability) {
			return enchantmentLevels;
		}

		float levels = itemEnchantability;

		for (int i = itemEnchantability + 1; i <= enchantmentLevels; i++) {
			if (i <= itemEnchantability * 2) {
				levels += 0.5F;
			} else {
				if (i > itemEnchantability * 3) {
					break;
				}

				levels += 0.25F;
			}
		}

		return Math.round(levels);
	}

	/**
	 * R196 {@code vm.calcEnchantmentLevelsForSlot:267-290}。
	 * 水瓶/未附魔金苹果的固定 2 级特例见 R196 {@code :269-271}，由调用方先行处理。
	 */
	public static int calcEnchantmentLevelsForSlot(RandomSource random, int slotIndex, int accessibleBookshelves,
			int itemEnchantability, boolean emeraldTable) {
		if (itemEnchantability <= 0) {
			return 0;
		}

		if (accessibleBookshelves > 24) {
			accessibleBookshelves = 24;
		}

		int enchantmentTablePower = (1 + accessibleBookshelves) * (emeraldTable ? 2 : 4);
		int enchantmentLevels = alteredByItemEnchantability(enchantmentTablePower, itemEnchantability);
		float fraction = (1.0F + slotIndex) / 3.0F;

		if (slotIndex < 2) {
			fraction += (random.nextFloat() - 0.5F) * 0.2F;
		}

		return Math.max(Math.round(enchantmentLevels * fraction), 1);
	}

	/** R196 {@code vm.getNumAccessibleBookshelves:52-127}。 */
	public static int numAccessibleBookshelves(Level level, BlockPos pos) {
		int numBookshelves = 0;
		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();

		for (int dy = 0; dy <= 1 && (dy != 1 || isAirOrPassable(level, x, y + 1, z)); dy++) {
			boolean[][] accessible = new boolean[5][5];

			if (isAirOrPassable(level, x, y + dy, z - 1)) {
				accessible[2][0] = true;

				if (isAirOrPassable(level, x - 1, y + dy, z - 1)) {
					accessible[0][1] = true;
					accessible[1][0] = true;
				}

				if (isAirOrPassable(level, x + 1, y + dy, z - 1)) {
					accessible[3][0] = true;
					accessible[4][1] = true;
				}
			}

			if (isAirOrPassable(level, x + 1, y + dy, z)) {
				accessible[4][2] = true;

				if (isAirOrPassable(level, x + 1, y + dy, z - 1)) {
					accessible[3][0] = true;
					accessible[4][1] = true;
				}

				if (isAirOrPassable(level, x + 1, y + dy, z + 1)) {
					accessible[4][3] = true;
					accessible[3][4] = true;
				}
			}

			if (isAirOrPassable(level, x, y + dy, z + 1)) {
				accessible[2][4] = true;

				if (isAirOrPassable(level, x + 1, y + dy, z + 1)) {
					accessible[4][3] = true;
					accessible[3][4] = true;
				}

				if (isAirOrPassable(level, x - 1, y + dy, z + 1)) {
					accessible[1][4] = true;
					accessible[0][3] = true;
				}
			}

			if (isAirOrPassable(level, x - 1, y + dy, z)) {
				accessible[0][2] = true;

				if (isAirOrPassable(level, x - 1, y + dy, z + 1)) {
					accessible[1][4] = true;
					accessible[0][3] = true;
				}

				if (isAirOrPassable(level, x - 1, y + dy, z - 1)) {
					accessible[0][1] = true;
					accessible[1][0] = true;
				}
			}

			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					if (accessible[2 + dx][2 + dz]
							&& level.getBlockState(new BlockPos(x + dx, y + dy, z + dz)).is(Blocks.BOOKSHELF)) {
						numBookshelves++;
					}
				}
			}
		}

		return numBookshelves;
	}

	/** abw:5537-5555, f:965-966; aqz.isSolid uses the canonical per-id/state table. */
	private static boolean isAirOrPassable(Level level, int x, int y, int z) {
		if (y < 0 || y > 255) return true;
		if (!level.hasChunk(x >> 4, z >> 4)) return false;
		var state = level.getBlockState(new BlockPos(x, y, z));
		if (state.isAir()) return true;
		if (state.is(Blocks.WATER) || state.is(Blocks.LAVA)) return false;
		return !MiteBlockSolidity.isSolid(state);
	}
}

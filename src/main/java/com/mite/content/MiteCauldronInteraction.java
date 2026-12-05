package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical {@code anj.onBlockActivated:74-166}（R196 炼药锅交互链）的集中适配点。
 *
 * <p>R196 只有**一个**炼药锅方块（{@code anj}，水位即方块元数据 0..3，{@code anj.h_:194-196}
 * {@code h_(metadata) = metadata}）；端口以现代 {@code Blocks.CAULDRON}（= 0）/ {@code Blocks.WATER_CAULDRON}
 * （{@code LEVEL} = 1..3）表达（与 {@link MiteRainCauldron} 同一映射）。
 *
 * <p>canonical 逐支：
 * <ol>
 *   <li>{@code :75-77} 锅上方为「平实心支撑面」（{@code abw.isBlockFaceFlatAndSolid(x,y+1,z,BOTTOM):6041-6043}）
 *       ⇒ 不交互；</li>
 *   <li>{@code :79-82} 空手 ⇒ 不交互；</li>
 *   <li>{@code :89-120} {@code ItemVessel}：{@code vessel_volume = min(getStandardVolume(), 3)}
 *       （金属桶/奶桶族 {@code wr}/{@code yi} 构造 {@code standard_volume = 4} ⇒ **3**；{@code ItemBowl} ⇒ **1**）
 *       —— **空容器** 且 锅体积 ≥ {@code vessel_volume} ⇒ 取水（非创造时
 *       {@code convertOneOfCurrentItem(getPeerForContents(akc.h))}）、体积 −= {@code vessel_volume}；
 *       **水容器** 且 锅体积 &lt; 3 ⇒ 倒水（非创造时换成空容器）、体积 = {@code ls.a(v + vessel_volume, 0, 3)}；</li>
 *   <li>{@code :121-133} 玻璃瓶（{@code yc.bv}）且 体积 &gt; 0 ⇒ 体积 −= 1、换成水瓶（{@code yc.bu} subtype 0）；</li>
 *   <li>{@code :134-146} 水瓶（{@code yc.bu} subtype 0）且 体积 &lt; 3 ⇒ 体积 += 1、换成玻璃瓶；</li>
 *   <li>{@code :147-158} 护甲（{@code wh}）：{@code armor.a(stack)}（{@code wh:109-113} = **皮革甲且带
 *       {@code display.color} 染色**）且 体积 &gt; 0 ⇒ {@code armor.c(stack)}（{@code wh:134-144} 删染色）
 *       体积 −= 1（**无**创造模式门）；</li>
 *   <li>{@code :160-163} 服务端且体积变化 ⇒ {@code world.b(x,y,z,volume,2)}（flag 2）+ {@code world.m(x,y,z,blockId)}。</li>
 * </ol>
 *
 * <p><b>适配</b>：{@code akc.h}（水材质）↔ 端口 {@code Content.WATER} / {@code mite:bowl_water}；
 * {@code player.bn.convertOneOfCurrentItem} ↔ {@code ItemUtils.createFilledResult}（与
 * {@link com.mite.mixin.CowMilkInteractionMixin} 同款）；{@code display.color} ↔ 现代
 * {@code DataComponents.DYED_COLOR}（vanilla 仅皮革甲可染 ⇒ 精确等价）。
 *
 * <p><b>登记（差异）</b>：① R196 交互集**只有**上述 4 支（容器/玻璃瓶/水瓶/皮革甲染色洗涤）⇒ 现代水炼药锅的
 * 旗帜/潜影盒洗涤与药水稀释**不保留**（R196 无）；② R196 无任何音效调用（忠实：不播音）；
 * ③ R196 {@code world.m(...)} 的客户端刷新由现代 {@code setBlock(..., 2)}（{@code UPDATE_CLIENTS}）承担。
 */
public final class MiteCauldronInteraction {
	private MiteCauldronInteraction() {
	}

	/** canonical {@code anj:86 cauldron_max_volume = 3}。 */
	public static final int MAX_VOLUME = 3;

	/** R196 水位（{@code anj.h_:194-196}）；非水/空炼药锅返回 {@code -1}（岩浆/细雪锅不属 R196）。 */
	public static int volume(BlockState state) {
		if (state.is(Blocks.CAULDRON)) {
			return 0;
		}

		if (state.is(Blocks.WATER_CAULDRON)) {
			return state.getValue(LayeredCauldronBlock.LEVEL);
		}

		return -1;
	}

	/** 水位 → 现代方块状态（0 → {@code CAULDRON}；1..3 → {@code WATER_CAULDRON LEVEL}）。 */
	public static BlockState stateFor(int volume) {
		return volume <= 0 ? Blocks.CAULDRON.defaultBlockState()
				: Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, volume);
	}

	/**
	 * canonical {@code anj.onBlockActivated:74-166}。
	 *
	 * @return {@code null} = 不适用（非 R196 炼药锅 ⇒ 交回现代实现）；否则为交互结果
	 */
	public static InteractionResult interact(BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, ItemStack held) {
		int volume = volume(state);

		if (volume < 0) {
			return null;
		}

		// anj:75-77：锅上方为「平实心支撑面」⇒ 不交互。
		BlockPos above = pos.above();

		if (level.getBlockState(above).isFaceSturdy(level, above, Direction.DOWN)) {
			return InteractionResult.PASS;
		}

		// anj:79-82：空手 ⇒ 不交互。
		if (held.isEmpty()) {
			return InteractionResult.PASS;
		}

		int before = volume;
		boolean actionPerformed = false;

		int vesselVolume = vesselVolume(held);

		if (vesselVolume > 0) {
			// anj:92-94：vessel_volume = min(getStandardVolume(), 3)。
			int v = Math.min(vesselVolume, MAX_VOLUME);

			if (isVesselEmpty(held)) {
				// anj:96-108：空容器 + 锅体积 ≥ vessel_volume ⇒ 取水。
				if (volume >= v) {
					if (level.isClientSide()) {
						return InteractionResult.SUCCESS;
					}

					if (!player.getAbilities().instabuild) {
						player.setItemInHand(hand, ItemUtils.createFilledResult(held, player,
								new ItemStack(vesselWaterPeer(held))));
					}

					volume -= v;
					actionPerformed = true;
				}
			} else if (isVesselWater(held) && volume < MAX_VOLUME) {
				// anj:109-120：水容器 + 锅体积 < 3 ⇒ 倒水（ls.a(v + vessel_volume, 0, 3)）。
				if (level.isClientSide()) {
					return InteractionResult.SUCCESS;
				}

				if (!player.getAbilities().instabuild) {
					player.setItemInHand(hand, ItemUtils.createFilledResult(held, player,
							new ItemStack(vesselEmptyPeer(held))));
				}

				volume = Mth.clamp(volume + v, 0, MAX_VOLUME);
				actionPerformed = true;
			}
		} else if (held.is(Items.GLASS_BOTTLE)) {
			// anj:121-133：玻璃瓶 + 体积 > 0 ⇒ 取水（换水瓶）。
			if (volume > 0) {
				if (level.isClientSide()) {
					return InteractionResult.SUCCESS;
				}

				if (!player.getAbilities().instabuild) {
					player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, waterBottle()));
				}

				volume--;
				actionPerformed = true;
			}
		} else if (isWaterBottle(held)) {
			// anj:134-146：水瓶 + 体积 < 3 ⇒ 倒水（换玻璃瓶）。
			if (volume < MAX_VOLUME) {
				if (level.isClientSide()) {
					return InteractionResult.SUCCESS;
				}

				if (!player.getAbilities().instabuild) {
					player.setItemInHand(hand, ItemUtils.createFilledResult(held, player,
							new ItemStack(Items.GLASS_BOTTLE)));
				}

				volume++;
				actionPerformed = true;
			}
		} else if (held.has(DataComponents.DYED_COLOR)) {
			// anj:147-158：皮革甲带染色（wh.a）且 体积 > 0 ⇒ 洗涤（wh.c 删 display.color）；无创造门。
			if (volume > 0) {
				if (level.isClientSide()) {
					return InteractionResult.SUCCESS;
				}

				held.remove(DataComponents.DYED_COLOR);
				volume--;
				actionPerformed = true;
			}
		}

		// anj:160-163：服务端且体积变化 ⇒ 写回水位（现代 flag 2 = UPDATE_CLIENTS）。
		if (!level.isClientSide() && volume != before) {
			level.setBlock(pos, stateFor(volume), 2);
		}

		return actionPerformed ? InteractionResult.SUCCESS : InteractionResult.PASS;
	}

	/**
	 * canonical {@code ItemVessel.getStandardVolume()}：金属桶族（{@code wr:4-6}）/奶桶（{@code yi:2-4}）
	 * = 4；{@code ItemBowl}（{@code ItemBowl:3-4}）= 1。非容器返回 {@code -1}。
	 */
	private static int vesselVolume(ItemStack held) {
		if (isBowl(held)) {
			return 1;
		}

		if (MiteAncientMetalBucket.metalOf(held.getItem()) != null) {
			return 4;
		}

		return -1;
	}

	private static boolean isVesselEmpty(ItemStack held) {
		if (held.is(bowlItem())) {
			return true;
		}

		return MiteAncientMetalBucket.contentOf(held.getItem()) == MiteAncientMetalBucket.Content.EMPTY;
	}

	private static boolean isVesselWater(ItemStack held) {
		if (held.is(bowlWaterItem())) {
			return true;
		}

		return MiteAncientMetalBucket.contentOf(held.getItem()) == MiteAncientMetalBucket.Content.WATER;
	}

	/** canonical {@code getPeerForContents(akc.h)}：同材质的水容器。 */
	private static Item vesselWaterPeer(ItemStack held) {
		if (isBowl(held)) {
			return bowlWaterItem();
		}

		Item peer = MiteMetalBuckets.itemFor(MiteAncientMetalBucket.metalOf(held.getItem()),
				MiteAncientMetalBucket.Content.WATER);
		return peer == null ? Items.WATER_BUCKET : peer;
	}

	/** canonical {@code getEmptyVessel()}：同材质的空容器。 */
	private static Item vesselEmptyPeer(ItemStack held) {
		if (isBowl(held)) {
			return bowlItem();
		}

		Item peer = MiteMetalBuckets.itemFor(MiteAncientMetalBucket.metalOf(held.getItem()),
				MiteAncientMetalBucket.Content.EMPTY);
		return peer == null ? Items.BUCKET : peer;
	}

	/** 现代 {@code Items.POTION} + {@code Potions.WATER} ≡ R196 {@code yc.bu} subtype 0（水瓶）。 */
	public static boolean isWaterBottle(ItemStack held) {
		PotionContents contents = held.get(DataComponents.POTION_CONTENTS);
		return held.is(Items.POTION) && contents != null && contents.is(Potions.WATER);
	}

	/** R196 {@code yc.bu}（{@code yp}）subtype 0 = 水瓶 ⇒ 现代 {@code POTION} + {@code Potions.WATER}。 */
	private static ItemStack waterBottle() {
		ItemStack stack = new ItemStack(Items.POTION);
		stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
		return stack;
	}

	private static boolean isBowl(ItemStack held) {
		return held.is(bowlItem()) || held.is(bowlWaterItem());
	}

	private static Item bowlItem() {
		return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mite", "bowl"))
				.orElse(Items.BOWL);
	}

	private static Item bowlWaterItem() {
		return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mite", "bowl_water"))
				.orElse(Items.BOWL);
	}
}

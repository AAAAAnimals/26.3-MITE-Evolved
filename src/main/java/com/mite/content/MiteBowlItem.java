package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 {@code ItemBowl.onItemRightClick:35-79} 的端口实现（碗内容物 = 水 / 空）。
 *
 * <pre>
 * ItemBowl:36      RaycastCollision rc = player.getSelectedObject(partial_tick, true)   // 含液体
 * ItemBowl:37-45   空碗：命中方块或相邻面侧为水（{@code akc.h}）→ 换成水碗（{@code getPeerForContents(kc.h)}）
 * ItemBowl:47-54   非空碗：命中面的**相邻方块**为 MITE 火（{@code aqz.aw}）且内容可灭火 → {@code world.douseFire} + 换算空碗
 * ItemBowl:56-73   水碗：命中作物(anr)/瓜茎(aqq)/蘑菇(aqz.ak) 时下移一格、面取 TOP；
 *                  若该方块是农田(aqz.aF) 且面为 TOP 且 {@code aof.fertilize} 成功 → 换算空碗
 *                  （aof.fertilize:237-252：**下界**（{@code world.t.f}）→ {@code blockFX(water_evaporation_in_hell)} 且不灌溉；
 *                   否则 {@code aof.water:198-209} 置含水量 7 + checkForMyceliumConditions）
 * </pre>
 *
 * <p>R196 是**单一入口**（{@code onItemRightClick}），命中取自 {@code getSelectedObject(partial_tick, true)}
 * （**含液体**）。现代右键分派为两入口：命中方块 → {@link #useOn}；未命中 → {@link #use}；且
 * {@code ServerPlayerGameMode.useItemOn} 在命中方块时**不**回落到 {@code useItem} ⇒ 两条路径互斥、不会双发。
 * 故端口：{@link #useOn} 承接**方块命中**（沿用现代 clicked pos/face，与 R196 射线命中等价），
 * {@link #use} 承接**未命中**（瞄准水面等）并用 R196 射线补全同一条 canonical 分支体（{@link #applyToHit}）。
 *
 * <p><b>未游戏验证</b>。水瓶（{@code yp:102-132}）的同一两条入口见 {@code R196WaterBottleUseMixin}。
 */
public class MiteBowlItem extends Item {
	private final boolean waterContent;

	public boolean hasContent() {
		return this.waterContent;
	}

	public MiteBowlItem(Item.Properties properties, boolean waterContent) {
		super(properties);
		this.waterContent = waterContent;
	}

	/**
	 * canonical {@code ItemBowl:36} {@code player.getSelectedObject(partial_tick, true)}：现代「未命中方块」的
	 * 右键入口。R196 射线含液体 ⇒ 瞄准水面（无方块命中）时经此补全「空碗取水」等分支。
	 */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		MiteRaycastCollision collision = MiteRaycast.getSelectedObject(level, player, true, false, null);

		if (collision == null || collision.entityHit() != null || collision.blockHit() == null
				|| collision.faceHit() == null) {
			return InteractionResult.PASS;
		}

		return applyToHit(level, player, hand, player.getItemInHand(hand), collision.blockHit(),
				collision.faceHit());
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();

		if (player == null) {
			return InteractionResult.PASS;
		}

		return applyToHit(context.getLevel(), player, context.getHand(), context.getItemInHand(),
				context.getClickedPos(), context.getClickedFace());
	}

	/** R196 {@code ItemBowl.onItemRightClick:37-79} 的共享分支体（{@code pos}/{@code face} = 命中的方块/面）。 */
	private InteractionResult applyToHit(Level level, Player player, InteractionHand hand, ItemStack stack,
			BlockPos pos, Direction face) {
		BlockState state = level.getBlockState(pos);

		if (!this.waterContent) {
			// ItemBowl:38-45：空碗点水（命中方块或其相邻面）→ 换成水碗。
			if (isWater(level, pos) || isWater(level, pos.relative(face))) {
				if (level instanceof ServerLevel) {
					convertHeld(player, hand, stack, MiteFoods.waterBowl);
				}

				return InteractionResult.SUCCESS.withoutItem();
			}

			return InteractionResult.PASS;
		}

		// ItemBowl:47-54：水碗点火焰 —— 命中面的**相邻方块**为 MITE 火（{@code aqz.aw} ↔ 现代 {@code Blocks.FIRE}）
		// 且内容可灭火（{@code ItemVessel.canContentsDouseFire} = 水）→ {@code world.douseFire} + 换算空碗。
		BlockPos neighbor = pos.relative(face);

		if (level.getBlockState(neighbor).is(Blocks.FIRE)) {
			if (level instanceof ServerLevel) {
				MiteAncientMetalBucket.douseFire(level, neighbor, player);
				convertHeld(player, hand, stack, MiteFoods.miteBowl);
			}

			return InteractionResult.SUCCESS.withoutItem();
		}

		// ItemBowl:62-65：命中作物/瓜茎/蘑菇 → 下移一格、面取 TOP。
		BlockPos farmPos = pos;
		Direction farmFace = face;

		if (state.getBlock() instanceof CropBlock || state.getBlock() instanceof StemBlock
				|| state.getBlock() instanceof MushroomBlock) {
			farmPos = pos.below();
			farmFace = Direction.UP;
		}

		if (farmFace != Direction.UP || !level.getBlockState(farmPos).is(Blocks.FARMLAND)) {
			return InteractionResult.PASS;
		}

		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.PASS;
		}

		// aof.fertilize:238-244：下界（{@code world.t.f}）→ 水蒸发 FX，**不灌溉**，但水仍被消耗（fertilize 返回 true）。
		if (server.dimension() == Level.NETHER) {
			MiteAncientMetalBucket.waterEvaporationInHellFX(server, farmPos.above());
			convertHeld(player, hand, stack, MiteFoods.miteBowl);

			return InteractionResult.SUCCESS.withoutItem();
		}

		if (!MiteFarmland.water(server, farmPos)) {
			return InteractionResult.PASS;
		}

		// aof.fertilize:246-249：浇水成功后 checkForMyceliumConditions(x,y,z,player)。
		MiteMycelium.checkForMyceliumConditions(server, farmPos, player);
		convertHeld(player, hand, stack, MiteFoods.miteBowl);

		return InteractionResult.SUCCESS.withoutItem();
	}

	private static boolean isWater(Level level, BlockPos pos) {
		return level.getFluidState(pos).is(FluidTags.WATER);
	}

	/** R196 {@code convertOneOfHeldItem}：非创造时消耗 1 个并给产物（同理 {@code MiteAncientMetalBucket.convertOne}）。 */
	private static void convertHeld(Player player, InteractionHand hand, ItemStack stack, Item result) {
		if (player == null || player.isCreative()) {
			return;
		}

		if (stack.getCount() == 1 && hand == InteractionHand.MAIN_HAND
				&& player instanceof net.minecraft.server.level.ServerPlayer server) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(server,
					new MiteAutoSwitchPayload(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()), 0));
		}
		stack.shrink(1);
		ItemStack produced = new ItemStack(result);

		if (stack.isEmpty()) {
			for (int i = 0; i < 36; i++) {
				ItemStack existing = player.getInventory().getItem(i);
				if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, produced)
						&& existing.getCount() < existing.getMaxStackSize()) {
					existing.grow(1);
					player.setItemInHand(hand, ItemStack.EMPTY);
					player.getInventory().setChanged();
					return;
				}
			}
			player.setItemInHand(hand, produced);
		} else if (!player.getInventory().add(produced)) {
			net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), produced);
		}
	}
}

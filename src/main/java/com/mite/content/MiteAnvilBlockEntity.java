package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * R196 {@code TileEntityAnvil}：持久化累积损伤 {@code damage}，并按 {@link MiteAnvilDamage} 换算阶段。
 *
 * <p>{@code addDamage:21-34}：{@code damage += amount}；{@code stage==3} → 破坏且不掉落；否则
 * 方块 metadata = {@code (metadata&3)|(stage<<2)}（移植侧以方块状态属性 {@code DAMAGE} 表达）。
 *
 * <p>材质：{@link MiteAnvilBlock#metalDurability()} 按方块材质取值（R196 7 种金属铁砧，
 * 铜/银/金 4、铁 8、古金属 16、秘银 64、艾德曼 256）。
 */
public class MiteAnvilBlockEntity extends BlockEntity {
	/** R196 {@code akc.f.durability}（铁）——方块非 {@link MiteAnvilBlock} 时的缺省。 */
	public static final int IRON_METAL_DURABILITY = 8;

	private int damage;
	private net.minecraft.network.chat.Component customName;

	public net.minecraft.network.chat.Component getCustomName() {
		return this.customName;
	}

	public void setCustomName(net.minecraft.network.chat.Component name) {
		this.customName = name;
		this.setChanged();
	}

	/** amv.tryPlaceFromHeldItem:243-246. Restore the item state without applying usage wear. */
	void restorePlacedDamage(ServerLevel level, BlockState state, int stage, int itemDamage,
			net.minecraft.network.chat.Component name) {
		this.damage = itemDamage;
		this.customName = name;
		if (state.getValue(MiteAnvilBlock.DAMAGE) != stage) {
			level.setBlock(this.getBlockPos(), state.setValue(MiteAnvilBlock.DAMAGE, stage), 3);
		}
		this.setChanged();
	}

	public MiteAnvilBlockEntity(BlockPos pos, BlockState state) {
		super(MiteBlocks.MITE_ANVIL_BE, pos, state);
	}

	public int getDamage() {
		return damage;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("damage", damage);
		output.storeNullable("CustomName", net.minecraft.network.chat.ComponentSerialization.CODEC, this.customName);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		damage = input.getIntOr("damage", 0);
		this.customName = parseCustomNameSafe(input, "CustomName");
	}

	/** R196 {@code TileEntityAnvil.addDamage:21-34}。 */
	public static void addDamage(ServerLevel level, BlockPos pos, int amount) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof MiteAnvilBlock block)
				|| !(level.getBlockEntity(pos) instanceof MiteAnvilBlockEntity anvil)) {
			return;
		}

		anvil.damage += amount;
		int stage = block.damageStage(anvil.damage);
		if (stage == 3) {
			// TileEntityAnvil:29 passes drop_as_item=false (abw:1190-1224).
			level.destroyBlock(pos, false);
		} else {
			if (state.getValue(MiteAnvilBlock.DAMAGE) != stage) {
				level.setBlock(pos, state.setValue(MiteAnvilBlock.DAMAGE, stage), 3);
			}
			anvil.setChanged();
		}
	}
}

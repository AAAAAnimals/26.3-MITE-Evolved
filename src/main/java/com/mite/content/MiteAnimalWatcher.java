package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * AI-U11 / AI-M05（2026-11-11）：R196 {@code EntityAnimalWatcher.java:1-332} 的挖掘状态与方法的**共享端口**。
 * 由僵尸族（{@code tw extends EntityAnimalWatcher}，端口 {@code ZombieDigMixin}）、食尸鬼
 * （{@code EntityGhoul extends EntityAnimalWatcher}）与土元素（{@code EntityEarthElemental extends EntityAnimalWatcher}）
 * 各持一个实例；尸妖（{@code EntityWight extends tm}）**不是** watcher。
 * 驱动它的 goal 是 {@link MiteWatchAnimalGoal}（{@code EntityAIWatchAnimal}，{@code EntityAnimalWatcher.java:12} 以 priority 1 登记）。
 *
 * <p>字段对应 {@code EntityAnimalWatcher.java:2-8}。NBT 与死亡取消由专用 Mixin 接入。仍需核验：
 * {@code partiallyDestroyBlock:47-49/102-104} 的 {@code akc.s} 材质专用音效（统一发 2001）。
 */
public final class MiteAnimalWatcher {
	private final Mob mob;
	/** {@code EntityAnimalWatcher.java:2-8}。 */
	public boolean isDestroyingBlock;
	public int destroyBlockX;
	public int destroyBlockY;
	public int destroyBlockZ;
	public int destroyBlockProgress;
	public int destroyBlockCooloff = 40;
	public int destroyPauseTicks;

	public MiteAnimalWatcher(Mob mob) {
		this.mob = mob;
	}

	/** EntityAnimalWatcher:301-312: only active digging writes these six keys. Pause is transient. */
	public void save(net.minecraft.world.level.storage.ValueOutput output) {
		if (!this.isDestroyingBlock) return;
		output.putBoolean("is_destroying_block", true);
		output.putInt("destroy_block_x", this.destroyBlockX);
		output.putInt("destroy_block_y", this.destroyBlockY);
		output.putInt("destroy_block_z", this.destroyBlockZ);
		output.putInt("destroy_block_progress", this.destroyBlockProgress);
		output.putInt("destroy_block_cooloff", this.destroyBlockCooloff);
	}

	/** EntityAnimalWatcher:315-325: absence preserves constructor defaults; malformed scalars use NBT zero. */
	public void load(net.minecraft.world.level.storage.ValueInput input) {
		var active = input.read("is_destroying_block", com.mojang.serialization.Codec.BOOL);
		if (active.isEmpty()) return;
		this.isDestroyingBlock = active.get();
		this.destroyBlockX = input.getIntOr("destroy_block_x", 0);
		this.destroyBlockY = input.getIntOr("destroy_block_y", 0);
		this.destroyBlockZ = input.getIntOr("destroy_block_z", 0);
		this.destroyBlockProgress = input.getIntOr("destroy_block_progress", 0);
		this.destroyBlockCooloff = input.getIntOr("destroy_block_cooloff", 0);
	}

	public Mob mob() {
		return this.mob;
	}

	/** 端口：R196SleepMixin / MiteDigger 的「当前挖掘坐标」（未挖掘 ⇒ null）。 */
	public BlockPos digTarget() {
		return this.isDestroyingBlock ? new BlockPos(this.destroyBlockX, this.destroyBlockY, this.destroyBlockZ) : null;
	}

	/** R196 实体是否为 {@code EntityAnimalWatcher}（排除尸妖）。 */
	public static MiteAnimalWatcher of(Object entity) {
		return entity instanceof MiteDigger digger ? digger.mite$watcher() : null;
	}

	/** {@code EntityAnimalWatcher.isHoldingItemThatPreventsDigging:15-18}（zl 剑族 / ItemCudgel(含 club) / ItemScythe）。 */
	public boolean isHoldingItemThatPreventsDigging() {
		ItemStack held = this.mob.getMainHandItem();

		if (held.isEmpty()) {
			return false;
		}

		MiteToolStats.Tool tool = MiteToolStats.of(held);

		if (tool == null) {
			return false;
		}

		return switch (tool.type()) {
			case "sword", "dagger", "knife", "scythe", "cudgel", "club" -> true;
			default -> false;
		};
	}

	/** {@code EntityAnimalWatcher.isDiggingEnabled:20-22}（tw:389-395 覆写经 {@link MiteDigger#mite$isDiggingEnabled}）。 */
	public boolean isDiggingEnabled() {
		return ((MiteDigger) this.mob).mite$isDiggingEnabled();
	}

	/** {@code EntityAnimalWatcher.blockWillFall:24-27}：BlockFalling | cactus | BlockMounted(火把/红石火把) | snow layer。 */
	public boolean blockWillFall(int x, int y, int z) {
		BlockState state = this.mob.level().getBlockState(new BlockPos(x, y, z));
		return state.getBlock() instanceof net.minecraft.world.level.block.FallingBlock
				|| state.is(Blocks.CACTUS)
				|| state.getBlock() instanceof net.minecraft.world.level.block.BaseTorchBlock
				|| state.is(Blocks.SNOW);
	}

	/** {@code of.getFootBlockPosY:2309-2310}。 */
	public int footBlockPosY() {
		return Mth.floor(this.mob.getY() + 1.0E-4F);
	}

	/** {@code of.isHoldingItemThatPreventsHandDamage:2545-2548}（端口 preventsHandDamage 集合同 R196WeakStrike:39-42）。 */
	private boolean isHoldingItemThatPreventsHandDamage() {
		ItemStack held = this.mob.getMainHandItem();
		return !held.isEmpty() && (MiteToolStats.of(held) != null || held.is(Items.STICK) || held.is(Items.BONE));
	}

	/** {@code EntityAnimalWatcher.partiallyDestroyBlock:29-108}。 */
	public void partiallyDestroyBlock() {
		int x = this.destroyBlockX;
		int y = this.destroyBlockY;
		int z = this.destroyBlockZ;

		if (!this.canDestroyBlock(x, y, z, true)) { // :33-34
			this.cancelBlockDestruction();
			return;
		}

		if (this.mob.getNoActionTime() > -400) { // :36 refreshDespawnCounter(-400)（nn:2799）
			this.mob.setNoActionTime(-400);
		}

		Level world = this.mob.level();
		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = world.getBlockState(pos);

		if (state.is(Blocks.CACTUS) && !this.isHoldingItemThatPreventsHandDamage() && world instanceof ServerLevel sl) { // :39-41
			this.mob.hurtServer(sl, sl.damageSources().cactus(), 1.0F);
		}

		if (++this.destroyBlockProgress < 10) { // :43-44
			this.isDestroyingBlock = true;
		} else {
			this.destroyBlockProgress = -1; // :46
			// :51-53 dropBlockAsEntityItem(harvestedBy=this) + setBlockToAir
			Block.dropResources(state, world, pos, world.getBlockEntity(pos), this.mob, this.mob.getMainHandItem());
			world.removeBlock(pos, false);

			if (this.blockWillFall(x, y + 1, z)) { // :54-67
				AABB box = this.mob.getBoundingBox().inflate(3.0, 1.0, 3.0);

				for (Mob living : world.getEntitiesOfClass(Mob.class, box, e -> e.isAlive())) {
					MiteMeleeAttackGoal ai = meleeTask(living);

					if (ai != null) {
						ai.mite$suppressAtLeast10();
					}
				}
			}

			ItemStack itemStack = this.mob.getMainHandItem(); // :69-72 onBlockDestroyed
			if (!itemStack.isEmpty() && MiteToolStats.of(itemStack) != null) {
				itemStack.hurtAndBreak(1, this.mob, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
			}

			this.isDestroyingBlock = false; // :74
			BlockState above = world.getBlockState(pos.above());

			if (above.getBlock() instanceof net.minecraft.world.level.block.FallingBlock) { // :76-78
				this.isDestroyingBlock = true;
				this.destroyPauseTicks = 10;
			} else if (!above.isAir() && !this.blockWillFall(x, y + 1, z)) { // :79-87
				if (y == this.footBlockPosY() && this.canDestroyBlock(x, y + 1, z, true)) {
					this.destroyBlockY++;
				} else {
					this.destroyBlockY--;
				}

				this.isDestroyingBlock = true;
				this.destroyPauseTicks = 10;
			} else if (y == this.footBlockPosY() + 1 // :88-94
					&& !MiteAiWorld.isAirOrPassableBlock(world, this.mob.getBlockX(), this.mob.getBlockY() + 2, this.mob.getBlockZ(), false)
					&& this.canDestroyBlock(x, y - 1, z, true)) {
				this.isDestroyingBlock = true;
				this.destroyPauseTicks = 10;
				this.destroyBlockY--;
			}

			if (MiteUnderminable.isUnderminable(above) && world instanceof ServerLevel sl) { // :96-98
				MiteUnderminable.tryToFall(sl, pos.above(), above);
			}
		}

		world.destroyBlockProgress(this.mob.getId(), pos, this.destroyBlockProgress); // :101 watchAnimal
		world.levelEvent(2001, pos, Block.getId(state)); // :105
	}

	/** {@code EntityAnimalWatcher.getEyePosForBlockDestroying:114-116} = getPrimaryPointOfAttack。 */
	public Vec3 eyePosForBlockDestroying() {
		return MiteAiWorld.meleeAttackPoint(this.mob);
	}

	/** {@code :118-121}。 */
	public Vec3 attackerLegPosForBlockDestroying() {
		return new Vec3(this.mob.getX(), this.mob.getY() + (double) (this.mob.getBbHeight() * 0.25F), this.mob.getZ());
	}

	/** {@code :123-126}。 */
	public static Vec3 targetEntityCenterPosForBlockDestroying(LivingEntity e) {
		return new Vec3(e.getX(), e.getY() + (double) (e.getBbHeight() / 2.0F), e.getZ());
	}

	/** {@code :128-131} ItemShovel。 */
	private boolean hasDownwardsDiggingTool() {
		MiteToolStats.Tool tool = MiteToolStats.of(this.mob.getMainHandItem());
		return tool != null && "shovel".equals(tool.type());
	}

	/** {@code :133-146}。 */
	private boolean isBlockClaimedByAnother(int x, int y, int z) {
		AABB bb = new AABB(this.mob.getX() - 4.0, this.mob.getY() - 4.0, this.mob.getZ() - 4.0,
				this.mob.getX() + 4.0, this.mob.getY() + 4.0, this.mob.getZ() + 4.0);

		for (net.minecraft.world.entity.Entity entity : this.mob.level().getEntities(this.mob, bb)) {
			MiteAnimalWatcher digger = of(entity);

			if (digger != null && digger.isDestroyingBlock && digger.destroyBlockX == x
					&& digger.destroyBlockY == y && digger.destroyBlockZ == z) {
				return true;
			}
		}

		return false;
	}

	/** {@code abw.getBlockCenterPos:5857-5858}。 */
	private static Vec3 blockCenter(int x, int y, int z) {
		return new Vec3((double) x + 0.50000001, (double) (y + 0.5F), (double) (z + 0.5F));
	}

	private boolean clipped(Vec3 origin, int x, int y, int z) {
		MiteRaycastCollision rc = MiteRaycast.forPhysicalReach(this.mob.level(), origin, blockCenter(x, y, z));
		return rc != null && (rc.isEntity() || rc.blockHit() != null
				&& (rc.blockHit().getX() != x || rc.blockHit().getY() != y || rc.blockHit().getZ() != z));
	}

	/** {@code EntityAnimalWatcher.canDestroyBlock:148-217}（逐行顺序）。 */
	public boolean canDestroyBlock(int x, int y, int z, boolean checkClipping) {
		if (this.isHoldingItemThatPreventsDigging()) { // :149
			return false;
		}

		int footY = this.footBlockPosY();
		if (y < footY && !this.hasDownwardsDiggingTool()) { // :154
			return false;
		}

		if (y > footY + 1) { // :158
			return false;
		}

		// :163 getDistanceSqFromDeltas(u-(x+0.5F), centerY-(y+0.5F), w-(z+0.5F)) > 3.25；centerY = v + P*0.5F（:110-112）
		double dx = this.mob.getX() - (double) (x + 0.5F);
		double dy = (this.mob.getY() + (double) (this.mob.getBbHeight() * 0.5F)) - (double) (y + 0.5F);
		double dz = this.mob.getZ() - (double) (z + 0.5F);
		if (dx * dx + dy * dy + dz * dz > 3.25) {
			return false;
		}

		if (checkClipping && this.clipped(this.eyePosForBlockDestroying(), x, y, z) // :167-175
				&& this.clipped(this.attackerLegPosForBlockDestroying(), x, y, z)) {
			return false;
		}

		BlockState state = this.mob.level().getBlockState(new BlockPos(x, y, z));
		if (state.isAir()) { // :177-180
			return false;
		}

		if (state.liquid()) { // :182-184
			return false;
		}

		if (this.mob instanceof MiteEarthElemental elemental // :187-192
				&& MiteBlockLevels.minLevel(state) <= elemental.getBlockHarvestLevel()) {
			return true;
		}

		MiteToolStats.Tool tool = MiteToolStats.of(this.mob.getMainHandItem());
		boolean hasEffectiveTool = tool != null && MiteToolStats.isEffective(tool, state); // :194-195
		// :208 `block != aqz.ba || !ar() && !aM()`：ar()=nn.h 无敌 / og.is_decoy；aM()=亡灵
		boolean cactusException = state.is(Blocks.CACTUS)
				&& (this.mob.isInvulnerable() || this.mob.getType().builtInRegistryHolder().is(net.minecraft.tags.EntityTypeTags.UNDEAD));
		boolean core = MiteToolStats.requiresTool(state) // :196-214
				&& (!MiteFrenzy.isFrenzied(this.mob) || MiteBlockLevels.minLevel(state) >= 2)
				&& !hasEffectiveTool
				&& !isDigException(state)
				&& !cactusException;
		return core ? false : !this.isBlockClaimedByAnother(x, y, z); // :215-216
	}

	/** {@code :199-214} 中除仙人掌外的例外集（aqz.J/A/z/K/aZ/aF/bb/P/ag/Q/apy/apg/bD/cB/bv）。 */
	private static boolean isDigException(BlockState state) {
		return state.is(Blocks.SAND) || state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK)
				|| state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.FARMLAND)
				|| state.is(Blocks.CLAY) || state.is(net.minecraft.tags.BlockTags.LEAVES)
				|| state.is(net.minecraft.tags.BlockTags.WOOL)
				|| state.is(Blocks.SPONGE) || state.is(Blocks.MYCELIUM) || state.is(Blocks.HAY_BLOCK)
				|| state.is(Blocks.GLASS_PANE) || state.is(Blocks.PUMPKIN)
				|| state.is(Blocks.CARVED_PUMPKIN) || state.is(Blocks.JACK_O_LANTERN)
				|| state.is(Blocks.MELON);
	}

	/** {@code EntityAnimalWatcher.setBlockToDig:219-238}。 */
	public boolean setBlockToDig(int x, int y, int z, boolean checkClipping) {
		if (!this.canDestroyBlock(x, y, z, checkClipping)) {
			return false;
		}

		this.isDestroyingBlock = true;
		if (x == this.destroyBlockX && y == this.destroyBlockY && z == this.destroyBlockZ) {
			return true;
		}

		if (y == this.footBlockPosY() + 1 && this.mob.level().getBlockState(new BlockPos(x, y, z)).is(Blocks.CACTUS)
				&& this.canDestroyBlock(x, y - 1, z, checkClipping)) {
			y--;
		}

		this.destroyBlockProgress = -1;
		this.destroyBlockX = x;
		this.destroyBlockY = y;
		this.destroyBlockZ = z;
		return true;
	}

	/** {@code EntityAnimalWatcher.cancelBlockDestruction:240-247}。 */
	public void cancelBlockDestruction() {
		if (this.isDestroyingBlock) {
			this.mob.level().destroyBlockProgress(this.mob.getId(),
					new BlockPos(this.destroyBlockX, this.destroyBlockY, this.destroyBlockZ), -1);
			this.isDestroyingBlock = false;
			this.destroyBlockProgress = -1;
			this.destroyBlockCooloff = 40;
		}
	}

	/** {@code EntityAnimalWatcher.getCooloffForBlock:249-282}；{@code EntityGhoul.getCooloffForBlock:119-120} 对总结果 /2。 */
	public int getCooloffForBlock() {
		int cooloff = this.superCooloff();
		return this.mob instanceof MiteGhoul ? cooloff / 2 : cooloff;
	}

	private int superCooloff() {
		BlockPos pos = new BlockPos(this.destroyBlockX, this.destroyBlockY, this.destroyBlockZ);
		BlockState state = this.mob.level().getBlockState(pos);
		if (state.isAir()) { // :251-253
			return 40;
		}

		int cooloff = (int) (300.0F * state.getDestroySpeed(this.mob.level(), pos)); // :255
		if (MiteFrenzy.isFrenzied(this.mob)) { // :256-258
			cooloff /= 2;
		}

		if (this.mob instanceof MiteEarthElemental elemental) { // :260-269
			if (elemental.isNormalClay()) {
				cooloff /= 4;
			} else if (elemental.isHardenedClay()) {
				cooloff /= 6;
			} else {
				cooloff /= 8;
			}
		}

		ItemStack held = this.mob.getMainHandItem();
		if (held.isEmpty()) { // :271-273
			return cooloff;
		}

		MiteToolStats.Tool tool = MiteToolStats.of(held);
		if (tool != null) { // :276-279
			cooloff = (int) (cooloff / (1.0F + MiteToolStats.miningSpeed(tool, state) * 0.5F));
		}

		return cooloff;
	}

	/** {@code EntityAnimalWatcher.l_():285-296}（在 super.l_() 之前执行）。 */
	public void entityTick() {
		if (this.isDestroyingBlock) {
			if (this.destroyPauseTicks == 0) {
				this.mob.getLookControl().setLookAt(this.destroyBlockX + 0.5F, this.destroyBlockY + 0.5F,
						this.destroyBlockZ + 0.5F, 10.0F, this.mob.getMaxHeadXRot()); // :288 h().a(...,10F,bp())
				if (!this.canDestroyBlock(this.destroyBlockX, this.destroyBlockY, this.destroyBlockZ, true)) {
					this.cancelBlockDestruction();
				}
			}
		} else {
			this.destroyBlockCooloff = 40;
			this.destroyBlockProgress = -1;
		}
	}

	public void swingArm() {
		this.mob.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
	}

	/** {@code og.getEntityAITask(qa.class):1670-1676} → {@code c.getTask}：首个 qa（插入序）。 */
	public static MiteMeleeAttackGoal meleeTask(Mob mob) {
		for (WrappedGoal wrapped : ((com.mite.mixin.MobGoalSelectorAccessor) mob).mite$goalSelector().getAvailableGoals()) {
			if (wrapped.getGoal() instanceof MiteMeleeAttackGoal melee) {
				return melee;
			}
		}

		return null;
	}

	static boolean isPlayer(LivingEntity e) {
		return e instanceof Player;
	}
}

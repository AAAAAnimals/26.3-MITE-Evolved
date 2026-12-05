package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * MITE 亡骨守卫（R196 {@code EntityLongdeadGuardian extends EntityLongdead}；`nt:225`）。
 *
 * <ul>
 *   <li>属性承 {@code EntityLongdead.az():43-48}（`isGuardian()` → maxHealth 24、attackDamage 8；
 *       followRange 40、movementSpeed 0.29）；经验 {@code :48} = 5 × 5 = 25；</li>
 *   <li>{@code addRandomWeapon():12-18}：若手持弓（{@code wp}）→ 备存一把远古金属匕首（{@code yc.daggerAncientMetal}）；</li>
 *   <li>{@code a/b:21-40}：{@code stowed_item_stack} 持久化；</li>
 *   <li>{@code c():56-80}：备存物存在时——无手持物 → 直接切换；否则每 10 tick 按目标距离切换
 *       （持远程武器且距离 &lt; 5 → 换近战；持近战且距离 &gt; 6 → 换远程）。</li>
 * </ul>
 *
 * <p><b>O-157（09-12）</b>：生成替代规则（{@code aci:75}
 * {@code EntityLongdead} 1/6 → 守卫）、生成权重未接；无生成蛋（R196 无蛋贴图）。
 */
public class MiteLongdeadGuardian extends MiteLongdead {
	private ItemStack stowedItemStack = ItemStack.EMPTY;

	public MiteLongdeadGuardian(EntityType<? extends Skeleton> type, Level level) {
		super(type, level);
		this.xpReward = 25; // R196 EntityLongdead:48 = 5 × (isGuardian() ? 5 : 3)
	}

	@Override
	public EntityType<? extends Skeleton> getType() {
		return MiteEntities.LONGDEAD_GUARDIAN;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);

		if (!this.stowedItemStack.isEmpty()) {
			// R196 EntityLongdeadGuardian.b:34-40：持久化 stowed_item_stack。
			output.store("stowed_item_stack", ItemStack.OPTIONAL_CODEC, this.stowedItemStack);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		// R196 EntityLongdeadGuardian.a:21-32：无该键 → null（端口用 EMPTY）。
		this.stowedItemStack = input.read("stowed_item_stack", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
	}

	/** R196 {@code EntityLongdeadGuardian.addRandomWeapon:9-13}; called after the main weapon, before armor. */
	public void prepareStowedDagger() {
		if (this.isHoldingRangedWeapon()) {
			ItemStack dagger = new ItemStack(MiteTools.TOOLS.get("ancient_metal_dagger"));
			this.stowedItemStack = MiteMobEquipment.randomizeForMob(this, dagger, true);
		}
	}

	/** R196 {@code EntityLongdeadGuardian.c():56-80}：备存物按目标距离切换。 */
	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (this.stowedItemStack.isEmpty()) {
			return;
		}

		if (this.getMainHandItem().isEmpty()) {
			this.swapHeldItemStackWithStowed();
			return;
		}

		if ((this.tickCount + this.getId() * 47) % 10 != 0) {   // O-292: getTicksExistedWithOffset() = nn:308-310
			return;
		}

		LivingEntity target = this.getTarget();

		// 视线 = canonical EntityLongdeadGuardian.c():67 `this.canSeeTarget(true)` → og:1666 → rg:21 → of:2223（#40）。
		if (target == null || !MiteRaycast.canEntityBeSeenFrom(level, target, this.getX(), this.getEyeY(), this.getZ(),
				Double.MAX_VALUE, true)) {
			return;
		}

		double distance = this.distanceTo(target);

		if (this.isHoldingRangedWeapon()) {
			if (distance < 5.0) {
				this.swapHeldItemStackWithStowed();
			}
		} else if (distance > 6.0) {
			this.swapHeldItemStackWithStowed();
		}
	}

	public ItemStack getStowedItemStack() {
		return this.stowedItemStack;
	}

	public void swapHeldItemStackWithStowed() {
		ItemStack held = this.getMainHandItem();
		this.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, this.stowedItemStack);
		this.stowedItemStack = held;
	}

	/** R196 {@code isHoldingRangedWeapon():62-64} = 手持弓（{@code wp}）。 */
	public boolean isHoldingRangedWeapon() {
		return this.getMainHandItem().getItem() instanceof BowItem;
	}

	/** R196 {@code EntityLongdeadGuardian.bV()} = 骷髅类型（data watcher 13）；负值（未掷定）按 R196 默认 0。 */
	private int mite$skeletonType() {
		int type = ((MiteSkeletonTypeHolder) this).mite$getSkeletonType();
		return type < 0 ? 0 : type;
	}

	/** R196 {@code EntityLongdeadGuardian.canStowItem:46-48}：类型 0 且物品为匕首（{@code ItemDagger}）或弓。 */
	public boolean canStowItem(net.minecraft.world.item.Item item) {
		if (this.mite$skeletonType() != 0) {
			return false;
		}

		return item instanceof BowItem || mite$isDagger(item);
	}

	/** R196 {@code EntityLongdeadGuardian.canNeverPickUpItem:50-53}。 */
	public boolean canNeverPickUpItem(net.minecraft.world.item.Item item) {
		return this.mite$skeletonType() == 0 && !this.canStowItem(item);
	}

	/**
	 * R196 {@code og:460/470 canNeverPickUpItem(item)} 的现代落点：{@code Mob.wantsToPickUp}
	 * （拾取前拦），返回 false 即永不拾取该物。登记：R196 {@code ItemDagger} 以物品 id 后缀
	 * {@code _dagger} 近似（端口无独立匕首类）。
	 */
	@Override
	public boolean wantsToPickUp(ServerLevel level, ItemStack stack) {
		return !this.canNeverPickUpItem(stack.getItem()) && super.wantsToPickUp(level, stack);
	}

	/** R196 {@code ItemDagger} 的端口近似：物品 id 以 {@code _dagger} 结尾。 */
	private static boolean mite$isDagger(net.minecraft.world.item.Item item) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath().endsWith("_dagger");
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityLongdead.az():43-48（isGuardian() 分支）：followRange 40、maxHealth 24、
		// movementSpeed 0.29、attackDamage 8。
		return Skeleton.createAttributes()
				.add(Attributes.MAX_HEALTH, 24.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.ATTACK_DAMAGE, 8.0)
				.add(Attributes.ARMOR, 0.0);
	}
}

package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * MITE 投掷砖（canonical {@code EntityBrick extends uq}）——工单 #40 §C。
 *
 * <ul>
 *   <li>{@code EntityBrick.e():19-22 = 0.07F}（重力）；{@code uq.c():71-77} 特判
 *       {@code EntityBrick}/{@code EntityGelatinousSphere} ⇒ 发射速度 **1.2F**（由发射处 {@code pow} 传入）；</li>
 *   <li>{@code EntityBrick.onImpact:25-45}：实体命中 `attackEntityFrom(nb.a(this, h()), **2.0F**)`；
 *       服务端命中方块若为 {@code aqz.bv}（**玻璃板** id 102）→ `world.destroyBlock`，否则 `rc.getBlockHit().a(...)`
 *       （现代 `BlockState.onProjectileHit`）；8× `brickpoof`（netherbrick 用 `brickpoof_netherrack`）；服务端消失。</li>
 *   <li>{@code getModelItem()} = 所投物品（brick / netherbrick）。</li>
 * </ul>
 *
 * <p><b>登记（适配，最小续接点）**：① R196 `brickpoof`/`brickpoof_netherrack` **非自定义粒子**——canonical
 * {@code bfl:2392-2395} = {@code new bdo(world, x, y, z, yc.aJ)} / {@code (…, yc.ca)}，即 {@code bdo}（物品碎裂粒子，
 * {@code bdo.a(par8Item.getIconFromSubtype(par9))} 取所投物品图标）⇒ 端口 `ParticleTypes.ITEM` + 所投物品栈
 * **精确等价**（8 次×1 粒、零初速，同 R196 `spawnParticle(…, 0,0,0)`）；
 * ② `aqz.bv`（玻璃板）以现代 `Blocks.GLASS_PANE` 表达（同 1.6.4 语义）；③ `ItemBrick.d(8)`（R196 最大堆叠 **8**）
 * 由 {@code ItemBrickUseMixin} 的 `getDefaultMaxStackSize` 覆写；④ 现代 `onProjectileHit` 与 R196 `block.a(...)` 判为等价。
 */
public class MiteThrownBrick extends ThrowableItemProjectile implements MiteR196Projectile {
	public MiteThrownBrick(EntityType<? extends MiteThrownBrick> type, Level level) {
		super(type, level);
	}

	public MiteThrownBrick(Level level, LivingEntity owner, ItemStack itemStack) {
		super(MiteEntities.THROWN_BRICK, owner, level, itemStack);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.BRICK;
	}

	/** canonical {@code uq.l_():158 setForBluntProjectile(this)}。 */
	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_BLUNT_PROJECTILE;
	}

	/** canonical {@code EntityBrick.e():19-22}：重力 0.07F。 */
	@Override
	public float mite$r196Gravity() {
		return 0.07F;
	}

	/** canonical {@code EntityBrick.onImpact:25-45}。 */
	@Override
	public boolean mite$onImpact(MiteRaycastCollision rc) {
		if (!(this.level() instanceof ServerLevel level)) {
			return true;
		}

		if (rc.isEntity()) {
			if (rc.entityHit() instanceof LivingEntity living) {
				living.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), 2.0F);
			}
		} else if (rc.blockHit() != null) {
			BlockPos pos = rc.blockHit();
			BlockState state = level.getBlockState(pos);

			if (state.is(Blocks.GLASS_PANE)) {
				level.destroyBlock(pos, true, this);
			} else {
				// EntityBrick:34-35 calls aqz.a directly. This custom impact never
				// enters Projectile.onHitBlock, where the shared callback mixin runs.
				MiteR196ProjectileBlockCallbacks.onProjectileHit(level, pos, state, this);
			}
		}

		ItemStack stack = this.getItem();
		ParticleOptions particle = stack.isEmpty() ? ParticleTypes.CRIT
				: new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack));

		for (int i = 0; i < 8; i++) {
			level.sendParticles(particle, this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		}

		this.discard();
		return true;
	}
}

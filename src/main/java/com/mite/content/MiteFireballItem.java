package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.Vec3;

/**
 * R196 物品 129 {@code xs}（{@code yc.java:134 new xs(129).b("fireball")}，材质 gunpowder/blaze/coal）：
 *
 * <pre>
 * xs.onItemRightClick:12-32
 *   RaycastCollision rc = player.getSelectedObject(partial_tick, false);
 *   if (rc == null || !rc.isBlock() || !rc.isNeighborAirBlock()) return false;
 *   if (!rc.canPlayerEditNeighborOfBlockHit(player, held)) return false;
 *   if (client) player.swingArm();
 *   else {
 *      world.playSoundAtBlock(x,y,z, "fire.ignite", 1.0F, yc.f.nextFloat() * 0.4F + 0.8F);
 *      world.c(x,y,z, aqz.aw.cF);                       // 放火
 *      if (!creative) player.convertOneOfHeldItem(null); // 消耗 1
 *   }
 *   return true;
 * </pre>
 *
 * <p>发射器行为（{@code he.java:1-25}）：以 0.3 格偏移 + {@code nextGaussian()*0.05} 的速度从发射口喷出
 * {@code uo}（小火焰弹），消耗 1，音效 {@code 1009}。
 *
 * <p><b>登记</b>：{@code yc.f} 是**类静态独立** {@code new Random()}（不消耗世界随机）⇒ 端口同样使用类静态
 * {@code java.util.Random}；{@code aqz.aw} = {@code minecraft:fire}。
 */
public class MiteFireballItem extends Item {
	/** canonical {@code yc.java:11 protected static Random f = new Random()}（独立随机源）。 */
	private static final java.util.Random SOUND_RANDOM = MiteR196ItemRandom.RANDOM;

	public MiteFireballItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		MiteRaycastCollision hit = MiteRaycast.getSelectedObject(level, player, false, false, null);
		if (hit == null || hit.blockHit() == null || hit.neighbor() == null) {
			return InteractionResult.PASS;
		}

		BlockPos neighbor = hit.neighbor();

		if (!level.isEmptyBlock(neighbor)) { // isNeighborAirBlock
			return InteractionResult.PASS;
		}

		if (!(player.mayBuild() || !stack.isEmpty())) { // canPlayerEditNeighborOfBlockHit（canonical uf:1990-1992）
			return InteractionResult.PASS;
		}

		if (level.isClientSide()) {
			// R196 player.swingArm()；现代用 InteractionResult.SUCCESS 的 SwingSource.PREDICTED 触发同一摆臂预测。
			return InteractionResult.SUCCESS;
		}

		level.playSound(null, neighbor, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F,
				SOUND_RANDOM.nextFloat() * 0.4F + 0.8F);
		level.setBlockAndUpdate(neighbor, Blocks.FIRE.defaultBlockState()); // world.c(x,y,z, aqz.aw)

		if (!player.getAbilities().instabuild) { // convertOneOfHeldItem
			stack.shrink(1);
		}

		return InteractionResult.SUCCESS_SERVER;
	}

	/** {@code he.java:1-25}：发射器喷小火焰弹。 */
	public static DispenseItemBehavior dispenserBehavior() {
		return new DefaultDispenseItemBehavior() {
			@Override
			protected ItemStack execute(BlockSource source, ItemStack stack) {
				ServerLevel level = source.level();
				Direction direction = source.state().getValue(DispenserBlock.FACING);
				Vec3 center = Vec3.atCenterOf(source.pos()).add(direction.getStepX() * 0.3F,
						direction.getStepY() * 0.3F, direction.getStepZ() * 0.3F); // var4 + var3.c()*0.3F ...
				Vec3 velocity = new Vec3(level.getRandom().nextGaussian() * 0.05 + direction.getStepX(),
						level.getRandom().nextGaussian() * 0.05 + direction.getStepY(),
						level.getRandom().nextGaussian() * 0.05 + direction.getStepZ()); // he:13-17
				level.addFreshEntity(new SmallFireball(level, center.x, center.y, center.z, velocity));
				stack.shrink(1); // var2.a(1)
				return stack;
			}

			@Override
			protected void playSound(BlockSource source) {
				source.level().levelEvent(1009, source.pos(), 0); // he:21-23
			}
		};
	}
}
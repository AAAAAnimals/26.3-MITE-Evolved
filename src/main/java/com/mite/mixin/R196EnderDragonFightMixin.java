package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.level.saveddata.SavedData;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * F-0258 ④：R196 末影龙死亡后的出口传送门 / 龙蛋建造（canonical {@code sk.java:451-464} + {@code sk.java:467-505}）。
 *
 * <p><b>canonical 语义</b>（逐行）：死亡计时 {@code bB == 200} 时，先按 {@code oa.a} 分片再补 200 点经验
 * （{@code sk:453-460}，已在 {@code R196EnderDragonMixin#mite$r196DeathXp} 落地），然后
 * {@code this.c(ls.c(this.u), ls.c(this.w))} 建传送门（{@code sk:467-505}）、{@code this.x()} 退出区块实体表
 * （{@code nn:174}，现代由 {@code tickDeath} 末尾的 {@code remove(KILLED)} 承担）。
 *
 * <p><b>传送门形状（{@code sk:467-505}）</b>：{@code var3 = 64} 固定高度、半径 4：
 * <ul>
 *   <li>{@code y = 63}：只有 {@code dx²+dz² <= 6.25} 的实心内芯放<b>基岩</b>；</li>
 *   <li>{@code y = 64}：{@code dx²+dz² <= 6.25} 放<b>末地传送门块</b>（{@code aqz.bM} = end_portal，{@code aqz.java:158}），
 *       外环 {@code <= 12.25} 放基岩；</li>
 *   <li>{@code y > 64}：圆内一律置空气；</li>
 *   <li>中心柱：{@code y=64/65/66} 基岩、{@code y=66} 四侧<b>墙上火把</b>朝外、{@code y=67} 基岩、{@code y=68} <b>龙蛋</b>
 *       （{@code aqz.bP} = dragon_egg，{@code aqz.java:161}）。</li>
 * </ul>
 *
 * <p><b>现代差异（{@code EnderDragonFight.java:404-421} + {@code :449-466}）</b>：{@code setDragonKilled} 调
 * {@code spawnExitPortal(true)}，后者用 {@code EndFeatures.END_PODIUM_ACTIVE} 结构特征摆 1.9+ 的 3×3 出口传送门，
 * 再 {@code spawnNewGateway()} 生成折跃门（R196 无此机制），龙蛋则放到 {@code MOTION_BLOCKING} 高度图的 podium 顶上。
 * 因此本 mixin 在 {@code setDragonKilled} HEAD 直接按 canonical 重建并取消现代分支（含取消折跃门）。
 *
 * <p><b>为何不拦 {@code spawnExitPortal(false)}</b>：该方法只服务于 1.9+ 的「旧存档里未激活出口传送门」懒生成
 * 分支，1.6.4 的出口传送门是末地世界生成里的固定结构（末地喷泉），只有龙死时按 {@code sk:467-505} 重建一次，
 * 没有「先占位、后再激活」的概念。拦掉它会改写「预生成结构已存在」的存档形态（R196 侧无对应语义可依据），
 * 所以这里只替换死亡路径，懒重激活路径原样留给原版 —— only the death path is replaced; the lazy-reactivation
 * path is left to vanilla and has no R196 counterpart.
 *
 * <p><b>坐标</b>：canonical 用龙死时的方块坐标（{@code ls.c(this.u)/ls.c(this.w)}），不是 fight origin；
 * {@code y} 固定 64（R196 末地岛高度，非高度图推算）。
 */
@Mixin(EnderDragonFight.class)
public abstract class R196EnderDragonFightMixin {
	@Shadow
	private ServerLevel level;

	@Shadow
	private net.minecraft.server.level.ServerBossEvent dragonEvent;

	@Shadow
	private boolean dragonKilled;

	@Shadow
	private boolean hasPreviouslyKilledDragon;

	@Inject(method = "setDragonKilled", at = @At("HEAD"), cancellable = true)
	private void mite$r196BuildExitPortal(EnderDragon dragon, CallbackInfo ci) {
		int cx = Mth.floor(dragon.getX());
		int cz = Mth.floor(dragon.getZ());

		this.mite$r196ExitPortal(cx, cz);

		this.dragonEvent.setProgress(0.0F);
		this.dragonEvent.setVisible(false);
		this.dragonKilled = true;
		this.hasPreviouslyKilledDragon = true;
		((SavedData) (Object) this).setDirty();

		ci.cancel();
	}

	/** canonical {@code sk.java:467-505}，逐条照抄半径/高度/方块。 */
	@org.spongepowered.asm.mixin.Unique
	private void mite$r196ExitPortal(int cx, int cz) {
		final int base = 64;
		final int radius = 4;

		for (int y = base - 1; y <= base + 32; y++) {
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					double d = dx * dx + dz * dz;

					if (d > (radius - 0.5) * (radius - 0.5)) {
						continue;
					}

					BlockPos pos = new BlockPos(cx + dx, y, cz + dz);

					if (y < base) {
						if (d <= (radius - 1 - 0.5) * (radius - 1 - 0.5)) {
							this.mite$r196Set(pos, Blocks.BEDROCK.defaultBlockState());
						}
					} else if (y > base) {
						this.mite$r196Set(pos, Blocks.AIR.defaultBlockState());
					} else if (d > (radius - 1 - 0.5) * (radius - 1 - 0.5)) {
						this.mite$r196Set(pos, Blocks.BEDROCK.defaultBlockState());
					} else {
						this.mite$r196Set(pos, Blocks.END_PORTAL.defaultBlockState());
					}
				}
			}
		}

		this.mite$r196Set(new BlockPos(cx, base, cz), Blocks.BEDROCK.defaultBlockState());
		this.mite$r196Set(new BlockPos(cx, base + 1, cz), Blocks.BEDROCK.defaultBlockState());
		this.mite$r196Set(new BlockPos(cx, base + 2, cz), Blocks.BEDROCK.defaultBlockState());

		this.mite$r196SetTorch(new BlockPos(cx - 1, base + 2, cz), Direction.WEST);
		this.mite$r196SetTorch(new BlockPos(cx + 1, base + 2, cz), Direction.EAST);
		this.mite$r196SetTorch(new BlockPos(cx, base + 2, cz - 1), Direction.NORTH);
		this.mite$r196SetTorch(new BlockPos(cx, base + 2, cz + 1), Direction.SOUTH);

		this.mite$r196Set(new BlockPos(cx, base + 3, cz), Blocks.BEDROCK.defaultBlockState());
		this.mite$r196Set(new BlockPos(cx, base + 4, cz), Blocks.DRAGON_EGG.defaultBlockState());
	}

	/** canonical {@code q.c(x,y,z,block)}：无掉落的直接放置。 */
	@org.spongepowered.asm.mixin.Unique
	private void mite$r196Set(BlockPos pos, BlockState state) {
		this.level.setBlockAndUpdate(pos, state);
	}

	/** canonical {@code q.f(..., aqz.av, metadata, 3)}：墙上火把，{@code facing} = 朝向（背离中心柱）。 */
	@org.spongepowered.asm.mixin.Unique
	private void mite$r196SetTorch(BlockPos pos, Direction facing) {
		BlockState torch = Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
		this.level.setBlockAndUpdate(pos, torch);
	}
}

package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 闪电（{@code sp.java}）的两处宿主副作用收口。
 *
 * <p><b>A-56 避雷针 / 铜氧化</b>：canonical {@code sp.java:1-91} 整类不含避雷针充能、也不含铜块
 * 氧化/除蜡随机走查；现代 {@code LightningBolt.tick} 在非 visual-only 分支无条件调用
 * {@code powerLightningRod()} 与 {@code clearCopperOnLightningStrike(level, strikePos)}
 * （{@code reference/mc-26.3-src/net/minecraft/world/entity/LightningBolt.java:110-111}，
 * 实现见 {@code :164-237}）。本 mixin 精准取消这两支，**不改**呼雷抽样链（{@code R196WeatherMixin}
 * 的 rarity/LCG 顺序）、也不改雷击伤害/火焰/音效。
 *
 * <p><b>A-57 放火门与散布</b>：canonical 建造期 {@code sp.java:14-30} 与闪烁期 {@code :49-56}
 * 的门是<b>「服务端 && {@code doFireTick} && 10×10 区块邻域已存在 && 目标为空气 && 火 isLegalAt」</b>；
 * 其中首次落雷额外要求 {@code world.r >= 2}（Normal/Hard），闪烁期<b>没有</b>难度门
 * （{@code :49} 只判 {@code !I && doFireTick && b(x,y,z,10)}）。落火位置就是闪电自身方块
 * （{@code ls.c(par4)}，即高度列首个空气格 = 地面上方一格），首次落雷再在 {@code ±1} 各轴上
 * 抽 4 次 {@code nextInt(3)-1}（顺序 x→y→z），每次独立判空气 + isLegalAt。
 *
 * <p>现代 {@code spawnFire(int)}（{@code LightningBolt.java:169-189}）只有
 * {@code canSpreadFireAround}（读 {@code FIRE_SPREAD_RADIUS_AROUND_PLAYER}）这一门，**既不查
 * {@code doFireTick} 也不查难度**，且把「首次 4 个附加火源」当作攻击来源计数用。故本 mixin 取消
 * 宿主 {@code spawnFire} 并在此重放 canonical 语义。{@code reference/MITE-R196-verified-src/abw.java:973-975}
 * 证实 {@code world.b(x,y,z,10)} = {@code doChunksNearChunkExist(x,y,z,10,true)} —— 是 21×21
 * 区块邻域的存在性判定，不是「周围 10 区块内有玩家」。
 *
 * <p><b>未覆盖</b>：canonical 建造期的 {@code ab.nextLong()} / {@code ab.nextInt(3)+1}
 * （{@code sp.java:12-13}）取自世界随机数；现代闪电在自身 {@code random} 上取 seed/flashes。
 * 该 RNG 抽样点差异本轮不处理（见 REPAIR-LOG-BATCH61.md 的待定案栏）。
 */
@Mixin(LightningBolt.class)
public abstract class R196LightningBoltMixin {
	/** 宿主 {@code LightningBolt.visualOnly}（{@code LightningBolt.java:38}，无 getter，须 Shadow）。 */
	@Shadow
	private boolean visualOnly;

	/** canonical {@code sp.java} 无避雷针充能。 */
	@Inject(method = "powerLightningRod", at = @At("HEAD"), cancellable = true)
	private void mite$noLightningRodPower(CallbackInfo ci) {
		ci.cancel();
	}

	/** canonical {@code sp.java} 无铜块氧化/除蜡随机走查。 */
	@Inject(method = "clearCopperOnLightningStrike", at = @At("HEAD"), cancellable = true)
	private static void mite$noCopperClearing(Level level, BlockPos struckPos, CallbackInfo ci) {
		ci.cancel();
	}

	/**
	 * 重放 canonical 放火链（{@code sp.java:14-30} 首次 / {@code :49-56} 闪烁）。
	 *
	 * <p>宿主以 {@code spawnFire(4)} 表示首次落雷、{@code spawnFire(0)} 表示每次闪烁，
	 * 与 canonical 的两处分支一一对应。
	 */
	@Inject(method = "spawnFire", at = @At("HEAD"), cancellable = true)
	private void mite$r196SpawnFire(int additionalSources, CallbackInfo ci) {
		ci.cancel();

		LightningBolt self = (LightningBolt) (Object) this;
		Level level = self.level();

		// sp.java:14 `!par1World.I`：仅服务端落火。
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		// 现代 visual-only 闪电（命令/调试）不落火，与宿主一致。
		if (this.visualOnly) {
			return;
		}
		// sp.java:14 / :49 的 `O().b("doFireTick")`。26.3 已把 doFireTick 折叠进
		// `fire_spread_radius_around_player`（GameRuleRegistryFix:25-37：doFireTick=false → 0），
		// 值为 0 即禁止火 tick。
		if (server.getGameRules().get(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER) == 0) {
			return;
		}

		int x = self.getBlockX();
		int y = self.getBlockY();
		int z = self.getBlockZ();

		// sp.java:14 `world.b(...,10)`：21×21 区块邻域必须已存在（abw.java:973-975, 977-1005）。
		if (!mite$chunksNearExist(server, x, y, z, 10)) {
			return;
		}

		boolean initialStrike = additionalSources > 0;
		// sp.java:14 首次落雷额外要求 `par1World.r >= 2`；闪烁期 sp.java:49 无此门。
		Difficulty difficulty = server.getDifficulty();
		if (initialStrike && difficulty != Difficulty.NORMAL && difficulty != Difficulty.HARD) {
			return;
		}

		RandomSource random = self.getRandom(); // A-57: sp.java:23-25 this.ab = entity rand
		// sp.java:18-20：闪电所在方块为空气且火合法 → 落火。
		mite$placeFire(server, x, y, z);

		if (initialStrike) {
			// sp.java:22-29：4 次 (±1,±1,±1) 偏移，依次抽 x 偏移、y 偏移、z 偏移（抽取顺序是合同）。
			for (int attempt = 0; attempt < 4; attempt++) {
				int fx = x + random.nextInt(3) - 1;
				int fy = y + random.nextInt(3) - 1;
				int fz = z + random.nextInt(3) - 1;
				mite$placeFire(server, fx, fy, fz);
			}
		}
	}

	/** {@code aqz.aw.isLegalAt} 的等效：目标空气 + 现代火方块在当前状态下可存活。 */
	@Unique
	private static void mite$placeFire(ServerLevel level, int x, int y, int z) {
		if (y < 0 || y >= 256) {
			return;
		}
		BlockPos pos = new BlockPos(x, y, z);
		if (!level.getBlockState(pos).isAir()) {
			return;
		}
		BlockState fire = BaseFireBlock.getState(level, pos);
		if (!fire.canSurvive(level, pos)) {
			return;
		}
		level.setBlockAndUpdate(pos, fire);
	}

	/** {@code abw.doChunksNearChunkExist:969-975 + checkChunksExist:977-1005}（include_empty=true）。 */
	@Unique
	private static boolean mite$chunksNearExist(ServerLevel level, int x, int y, int z, int radius) {
		if (y < 0 || y >= 256) {
			return false;
		}
		int cx = x >> 4;
		int cz = z >> 4;
		var source = level.getChunkSource();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (!source.hasChunk(cx + dx, cz + dz)) {
					return false;
				}
			}
		}
		return true;
	}
}

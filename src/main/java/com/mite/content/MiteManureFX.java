package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * canonical {@code abw.blockFX:5907-5921} + {@code bcw.handleBlockFX:1711-1712} + {@code ItemManure.particleEffect:78-104}
 * 的 manure 方块效果集中适配。
 *
 * <ul>
 *   <li>{@code blockFX}：仅服务端，构造带坐标包，以 **64.0** 范围、**当前维度**广播；**不抽粒子数量随机**；
 *       距离判定经 {@code hn.a:663-674} 用玩家**双精度位置** {@code u/v/w}，且严格 {@code < 64*64}；</li>
 *   <li>{@code handleBlockFX:1711-1712}：manure 分支**仅** {@code ItemManure.particleEffect(world,x,y,z, 2 + world.s.nextInt(3))}
 *       （**2~4 粒子，客户端世界 RNG**）；**无声音**（{@code :1710} 的 random.fizz 属于前一个 smoke_and_steam 分支）；</li>
 *   <li>{@code particleEffect:78-104}：{@code num==0} 才回退 4；每粒三次 {@code f.nextGaussian()*0.02}（速度）+ 三次
 *       {@code f.nextFloat()}（位置：x/z 偏移与 y 的 {@code *0.1F}）；x/y/z 为 **int**，{@code x + f.nextFloat()} 先 float 相加再提升；
 *       y 基准 = 方块 bounds 最大 Y + 0.15；{@code f} 是独立 static Random（{@code yc:11}），**非**世界玩法 RNG。</li>
 * </ul>
 *
 * <p><b>近似标注</b>：现代无 manure 专用粒子，暂用 {@code ENTITY_EFFECT} + 颜色 0.4/0.3/0.2（canonical {@code bfl:2425-2428}）
 * 近似——纹理/运动/寿命不等价（canonical {@code beq:4-31}/父类 {@code beg}），**未完成**；
 * {@code block.getBlockBoundsMaxY} → {@code state.getShape().max(Y)} 亦近似。
 */
public final class MiteManureFX {
	private MiteManureFX() {
	}

	/** canonical {@code yc:11}：独立 static Random（非世界玩法 RNG）。 */
	private static final Random PARTICLES_RANDOM = new Random();

	/** canonical {@code abw.blockFX:5907-5921} + {@code hn.a:663-674}：仅服务端；同维度、严格 {@code <64}（玩家双精度位置）。 */
	public static void broadcast(ServerLevel level, BlockPos pos) {
		MiteManureFXPayload payload = new MiteManureFXPayload(pos.getX(), pos.getY(), pos.getZ());
		double radiusSq = 64.0 * 64.0;
		for (ServerPlayer player : level.players()) {
			double dx = pos.getX() - player.getX();
			double dy = pos.getY() - player.getY();
			double dz = pos.getZ() - player.getZ();
			if (dx * dx + dy * dy + dz * dz < radiusSq) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
			}
		}
	}

	/** canonical {@code ItemManure.particleEffect:78-104}：{@code num==0→4}；三 nextGaussian + 三 nextFloat；x/y/z 为 int。 */
	public static void particleEffect(Level level, int x, int y, int z, int numParticles) {
		if (numParticles == 0) {
			numParticles = 4;
		}
		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = level.getBlockState(pos);
		double maxY = state.isAir() ? 1.0 : state.getShape(level, pos).max(Direction.Axis.Y);

		for (int i = 0; i < numParticles; i++) {
			double vx = PARTICLES_RANDOM.nextGaussian() * 0.02;
			double vy = PARTICLES_RANDOM.nextGaussian() * 0.02;
			double vz = PARTICLES_RANDOM.nextGaussian() * 0.02;
			float px = x + PARTICLES_RANDOM.nextFloat();          // int + float → float（原式），再提升 double
			double py = y + maxY + 0.15F + PARTICLES_RANDOM.nextFloat() * 0.1F;
			float pz = z + PARTICLES_RANDOM.nextFloat();
			level.addParticle(
					com.mite.content.MiteParticles.MANURE,
					px, py, pz, vx, vy, vz);
		}
	}
}

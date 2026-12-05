package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * canonical {@code EnumBlockFX} 的**服务端发送点**（{@code abw.blockFX:5907-5921}）。
 *
 * <p><b>A-188/A-189 修正（第45批）</b>：canonical 的方块 FX 由**客户端**解释
 * （{@code bcw.handleBlockFX:1675-1758}）——粒子抖动用客户端 {@code Math.random()}、音高用客户端连接随机。
 * 旧实现（第44批）在服务端 {@code sendParticles} + {@code RandomSource.create()}，虽然分布等价，但
 * ① 随机数归属于服务端、② 收件人门用 {@code sendParticles} 的 32 格而非 canonical 的 64 格、
 * ③ {@code FIRE_EXTINGUISH} 覆盖了 {@code random.fizz}。现改为只投递 {@link MiteR196BlockFxPayload}，
 * 逐分支解释见 {@link MiteR196BlockFxClientFX}。
 *
 * <p>调用点签名保持不变（{@link MiteBlockDissolve} 传 {@link ServerLevel}、{@link MiteAncientMetalBucket}
 * 传 {@link Level}）；非服务端调用直接忽略（canonical {@code abw.blockFX} 亦然）。
 */
public final class MiteBlockFX {
	private MiteBlockFX() {
	}

	/** {@code bcw:1693-1700}（{@code steam}）：8×explode + fizz（0.5 / 2.6±0.8）。 */
	public static void steam(Level level, BlockPos pos) {
		send(level, pos, MiteR196BlockFxClientFX.STEAM);
	}

	/** {@code bcw:1693-1700}（{@code steam_particles_only}）：8×explode，**无** fizz。 */
	public static void steamParticlesOnly(Level level, BlockPos pos) {
		send(level, pos, MiteR196BlockFxClientFX.STEAM_PARTICLES_ONLY);
	}

	/** {@code bcw:1701-1710}（{@code smoke_and_steam}）：6×largesmoke + 6×explode + fizz。 */
	public static void smokeAndSteam(Level level, BlockPos pos) {
		send(level, pos, MiteR196BlockFxClientFX.SMOKE_AND_STEAM);
	}

	/** {@code bcw:1681-1686}（{@code lava_mixing_with_water}）：8×largesmoke（**y 固定 +1.2**）+ fizz。 */
	public static void lavaMixingWithWater(Level level, BlockPos pos) {
		send(level, pos, MiteR196BlockFxClientFX.LAVA_MIXING_WITH_WATER);
	}

	/** {@code bcw:1687-1692}（{@code water_evaporation_in_hell}）：8×largesmoke（三轴均匀）+ fizz。 */
	public static void waterEvaporationInHell(Level level, BlockPos pos) {
		send(level, pos, MiteR196BlockFxClientFX.WATER_EVAPORATION_IN_HELL);
	}

	/** {@code bcw:1747-1754}（{@code item_consumed_by_lava}）：10×smoke（±0.25 均匀）+ fizz 0.4 / 2.0+f*0.4。 */
	public static void itemConsumedByLava(Level level, BlockPos pos) {
		send(level, pos, MiteR196BlockFxClientFX.ITEM_CONSUMED_BY_LAVA);
	}

	private static void send(Level level, BlockPos pos, int kind) {
		if (level instanceof ServerLevel serverLevel) {
			MiteR196BlockFxPayload.send(serverLevel, pos, kind);
		}
	}
}
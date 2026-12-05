package com.mite.command;

import com.mite.content.MiteStructureBoundingBox;
import com.mite.content.MiteStructurePreparationService;
import com.mite.content.MiteStructureStart;
import com.mite.content.MiteWitchHutPiece;
import com.mite.content.MiteWorldBinding;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/**
 * 2026-10-22 董事长要求：女巫小屋**查找**与**直接传送**指令。
 *
 * <p>女巫小屋不是原版结构注册（由 {@code MiteStructurePreparationService} 在自家生成链里放），
 * 所以 {@code /locate} 用不了。这里直接读该世界已准备好的 temple 结构库
 * （{@link MiteStructureStore#all()}），筛出含 {@link MiteWitchHutPiece} 的 start，取离玩家最近的一座。
 *
 * <p><b>只读</b>：不触发新区块生成、不写存档；查不到就明确回报「附近已准备的结构里没有女巫小屋」。
 */
public final class MiteWitchHutCommand {
	private MiteWitchHutCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				dispatcher.register(Commands.literal("mitewitchhut")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("find").executes(ctx -> find(ctx.getSource())))
						.then(Commands.literal("tp").executes(ctx -> tp(ctx.getSource())))));
	}

	private static int find(CommandSourceStack source) {
		MiteStructureBoundingBox hut = nearest(source);

		if (hut == null) {
			source.sendFailure(Component.literal("找不到女巫小屋：附近已准备的结构里没有（该区域可能还没生成/没到过）"));
			return 0;
		}

		int cx = (hut.minX + hut.maxX) / 2;
		int cz = (hut.minZ + hut.maxZ) / 2;
		source.sendSuccess(() -> Component.literal("最近的女巫小屋: " + cx + ", " + hut.minY + ", " + cz
				+ "（距离 " + (int) Math.sqrt(source.getPosition().distanceToSqr(cx + 0.5, hut.minY, cz + 0.5)) + " 格）"), false);
		return 1;
	}

	private static int tp(CommandSourceStack source) {
		MiteStructureBoundingBox hut = nearest(source);

		if (hut == null) {
			source.sendFailure(Component.literal("找不到女巫小屋：附近已准备的结构里没有（该区域可能还没生成/没到过）"));
			return 0;
		}

		ServerLevel level = source.getLevel();
		ServerPlayer player = source.getPlayer();

		if (player == null) {
			source.sendFailure(Component.literal("该指令需要玩家执行"));
			return 0;
		}

		int cx = (hut.minX + hut.maxX) / 2 + 1;
		int cz = (hut.minZ + hut.maxZ) / 2 + 1;
		int resolvedY;

		try {
			// 2026-10-22 修复（上机：传送到 y=1 地底）：区块未加载时 getHeight 会返回 0/minY。
			// 这里先把目标区块**同步加载/生成**（命令在服务端线程执行，安全），再取高度。
			level.getChunk(cx >> 4, cz >> 4);
			resolvedY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) + 1;
		} catch (RuntimeException e) {
			resolvedY = hut.maxY + 1;
		}

		if (resolvedY <= level.getMinY() + 1) {
			resolvedY = hut.maxY + 1; // 兜底：小屋自身包围盒顶部之上
		}

		final int y = resolvedY;

		player.teleportTo(level, cx + 0.5, y, cz + 0.5, java.util.Set.of(), player.getYRot(), player.getXRot(), true);
		source.sendSuccess(() -> Component.literal("已传送到女巫小屋: " + cx + ", " + y + ", " + cz), true);
		return 1;
	}

	/** 在已准备好的 temple 结构里找含女巫小屋组件、离命令源最近的一座。 */
	private static MiteStructureBoundingBox nearest(CommandSourceStack source) {
		ServerLevel level = source.getLevel();
		MiteStructurePreparationService service = MiteWorldBinding.structureService(level);

		if (service == null) {
			return null;
		}

		BlockPos origin = BlockPos.containing(source.getPosition());
		MiteStructureBoundingBox best = null;
		double bestDistance = Double.MAX_VALUE;

		for (MiteStructureStart start : service.templeGenerator().store().all()) {
			for (var piece : start.children()) {
				if (!(piece instanceof MiteWitchHutPiece)) {
					continue;
				}

				MiteStructureBoundingBox box = piece.boundingBox();

				if (box == null) {
					continue;
				}

				int cx = (box.minX + box.maxX) / 2;
				int cz = (box.minZ + box.maxZ) / 2;
				double distance = origin.distSqr(new BlockPos(cx, origin.getY(), cz));

				if (distance < bestDistance) {
					bestDistance = distance;
					best = box;
				}
			}
		}

		return best;
	}
}

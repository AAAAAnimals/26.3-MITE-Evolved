package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * R196 {@code uf.getOutOfBed:1462-1512} + {@code uf.inBed:1523-1525} + {@code jv:563-568} 的忠实移植。
 *
 * <p><b>坐标口径（本次移植的关键换算，逐条登记）</b>：R196 的玩家实体在服务端把 {@code v} 存成
 * **眼高坐标**（{@code uf.getFootPosY:1043-1044} = {@code v - 1.62}，{@code nn.setPosition:240}
 * 用 {@code par3 - this.N} 定位包围盒；{@code uf.N:44} 常态 1.62）。26.3 的 {@code Entity#getY()/setPos}
 * 一律是**脚位**，故本类在两端各做一次常量换算：
 * <ul>
 * <li>记录（{@code uf:1423-1425}）：存 {@code getY()}（脚位），写档时 +1.62；</li>
 * <li>{@code uf:1485} {@code setPosition(px, py + N, pz)}：{@code N} 已由 {@code d_():1059} 复位成 1.62
 * ⇒ canonical 落点 {@code v' = py_eye + 1.62} ⇒ 26.3 脚位 {@code = py_eye}（即「脚位 = 上床前眼高」，
 * 是 canonical 原样保留的 +1.62 抬升，未做任何修正）；</li>
 * <li>{@code uf:1487} {@code setPosition(new.a+0.5, new.b + N, new.c+0.5)}：{@code new.b} 是方块 y（脚位基准）
 * ⇒ 26.3 脚位 {@code = new.b}，水平 +0.5。</li>
 * </ul>
 *
 * <p><b>落点搜索</b>：{@code anb.getNearestEmptyChunkCoordinates:167-237} 由
 * {@link MiteRespawnSearch} 承载（本批只补上 canonical 需要的 <b>prescribed_pos</b> 入口，
 * 候选顺序/射线/兜底一字未改）。
 *
 * <p><b>朝向</b>：{@code uf:1491-1494} 无注视实体时看向 {@code getBlockCenterPos(bed)}
 * （{@code abw:5857-5859} = {@code x+0.50000001, y+0.5, z+0.5}）；{@code pe.getYawForLookingAt:66-68}
 * 与 {@code pe.getPitchForLookingAt:70-75} 按宿主 {@code setYRot/setXRot} 约定落地（见方法内注释）。
 */
public final class MiteBedRecovery {
	/** canonical {@code uf.y_offset_on_client_and_eye_height_on_server:44}（玩家常态眼高）。 */
	public static final float R196_EYE_HEIGHT = 1.62F;

	private MiteBedRecovery() {
	}

	/** canonical {@code uf.inBed():1523-1525}：{@code bed_location != null && (q.I || 该方块 == 床)}。 */
	public static boolean inBed(ServerPlayer player) {
		return player.getSleepingPos()
				.map(pos -> player.level().getBlockState(pos).getBlock() instanceof AbstractBedBlock)
				.orElse(false);
	}

	/**
	 * canonical {@code uf.getOutOfBed(nn entity_to_look_at)}（{@code uf.java:1462-1512}），
	 * 只移植本批 A-70 的落点/朝向/挤压标志；{@code setSizeNormal()}/{@code d_()} 由宿主
	 * {@code LivingEntity.stopSleeping:3847-3869}（{@code setPose(STANDING)}、清床位）承担。
	 *
	 * @param bedLocation canonical {@code this.bed_location}（唤醒路径 = {@code getSleepingPos()}）
	 */
	public static void getOutOfBed(ServerPlayer player, BlockPos bedLocation) {
		// uf:1465 `if (this.bed_location != null)` —— 床位缺失时整段（含朝向）跳过。
		if (bedLocation == null) {
			return;
		}

		MiteBedRecoveryState state = (MiteBedRecoveryState) player;
		double beforeX = state.mite$getPosXBeforeBed();
		double beforeY = state.mite$getPosYBeforeBed();
		double beforeZ = state.mite$getPosZBeforeBed();

		ServerLevel level = player.level();
		BlockPos target;
		BlockState bedState = level.getBlockState(bedLocation);

		// uf:1470 `if (q.a(x,y,z) == aqz.X.cF)`：床上仍是床方块。
		if (bedState.getBlock() instanceof AbstractBedBlock) {
			Direction facing = bedState.hasProperty(BedBlock.FACING) ? bedState.getValue(BedBlock.FACING) : Direction.NORTH;
			// uf:1472-1474：anb.getNearestEmptyChunkCoordinates(q, x,y,z, 0, getVec3(pos_x/y/z_before_bed))。
			// prescribed 以 canonical 眼高口径传入：x/z 与脚位同值，y 为脚位 + 1.62。
			MiteRespawnSearch.Position found = MiteRespawnSearch.find(MiteRespawnRuntime.searchWorld(level),
					bedLocation.getX(), bedLocation.getY(), bedLocation.getZ(),
					MiteRespawnRuntime.direction(facing), 0,
					new MiteRespawnSearch.Prescribed(beforeX, beforeY + R196_EYE_HEIGHT, beforeZ));
			// uf:1475-1477：搜不到 ⇒ 床头上方一格。
			target = found == null
					? new BlockPos(bedLocation.getX(), bedLocation.getY() + 1, bedLocation.getZ())
					: new BlockPos(found.x(), found.y(), found.z());
		} else {
			// uf:1478-1480：床已被拆 ⇒ 以床坐标为目标。
			target = bedLocation;
		}

		// uf:1482-1488：命中「上床前坐标所在的方块」时用记录值，否则取目标方块中心。
		double beforeEyeY = beforeY + R196_EYE_HEIGHT;
		if (target.getX() == Mth.floor(beforeX)
				&& target.getY() == Mth.floor(beforeEyeY + 0.95F)
				&& target.getZ() == Mth.floor(beforeZ)) {
			player.setPos(beforeX, beforeY, beforeZ);
		} else {
			player.setPos(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D);
		}

		// uf:1491-1494：无注视实体 ⇒ 看向 getBlockCenterPos(bed) = (x+0.50000001, y+0.5, z+0.5)。
		// pe:66-68 yaw = atan2(eye.z - target.z, target.x - eye.x)；pe:70-75 pitch = -atan2(dy, horiz)。
		// 宿主 setYRot/setXRot 使用 1.6.4 同族约定（宿主 LivingEntity.stopSleeping:3858-3862 亦然），
		// 直接按 canonical 公式求值，不做 ±90° 改写。
		Vec3 eye = player.getEyePosition();
		double targetX = bedLocation.getX() + 0.50000001D;
		double targetY = bedLocation.getY() + 0.5D;
		double targetZ = bedLocation.getZ() + 0.5D;
		double deltaX = targetX - eye.x;
		double deltaZ = targetZ - eye.z;
		double deltaY = targetY - eye.y;
		double horizontal = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
		float yaw = (float) (StrictMath.atan2(eye.z - targetZ, targetX - eye.x) * 180.0D / Math.PI);
		float pitch = (float) (-(StrictMath.atan2(deltaY, horizontal) * 180.0D / Math.PI));
		player.setYRot(yaw);
		player.setXRot(pitch);

		// uf:1510：服务端唤醒后置 try_push_out_of_blocks（由 jv:563-568 在下一 tick 消费）。
		state.mite$setTryPushOutOfBlocks(true);
	}

	/** canonical {@code jv:563-568}：{@code if (try_push_out_of_blocks && ac > 1) { pushOutOfBlocks(); clear; }}。 */
	public static void tickPushOutOfBlocks(ServerPlayer player) {
		MiteBedRecoveryState state = (MiteBedRecoveryState) player;
		if (!state.mite$isTryPushOutOfBlocks()) {
			return;
		}

		// jv:563 `this.ac > 1`（ac = ticksExisted）⇒ 26.3 tickCount。
		if (player.tickCount > 1) {
			// jv:564-565：返回值被丢弃（canonical 的 if 体为空），只要有调用即可。
			R196PushOutOfBlocks.push(player);
			state.mite$setTryPushOutOfBlocks(false);
		}
	}
}

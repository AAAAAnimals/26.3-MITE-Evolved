package com.mite.mixin.client;

import com.mite.content.MiteR196DoorDamageEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.renderer.LevelEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 AI 破门进度事件（{@link MiteR196DoorDamageEvent#ID}）的客户端分派。
 *
 * <p>canonical {@code bfl.java:2587-2636}（2001 分派）+ {@code beh.java:152-174}（破门粒子）：
 * <ul>
 *   <li>位 17 {@code SFX_2001_SUPPRESS_SOUND}（{@code bfl.java:88}）⇒ 不播 break 音；</li>
 *   <li>位 19 {@code SFX_2001_FOR_AI_BREAK_DOOR}（{@code bfl.java:90}）⇒ 用
 *       {@code addBlockDestroyEffectsForPortalDamage}：只对「木制传送门」类（门 / 栅栏门 / 活板门，
 *       {@code alg.java:198-200}）生效，按方块 AABB 取 4 个随机点，
 *       速度 {@code (sample - center)} 的 x/z 各乘 {@code 0.4F}、y 置 0（{@code beh.java:162-172}）。</li>
 * </ul>
 *
 * <p>服务端等价位置：{@code content/MiteBreakWoodenDoorGoal.java}（canonical {@code pj.java:45} 的移植）。
 *
 * <p>已知差异（已登记回执）：canonical 还对粒子 {@code fx.h *= 0.5F}（{@code beh.java:170}）；
 * 26.3 {@code TerrainParticle} 构造后没有等价的公开「尺度/寿命乘子」字段，本实现保留其默认值，
 * 视觉上粒子略大/略久 ⇒ 属接口适配差异，待有粒子类移植需求时补齐。
 */
@Mixin(LevelEventHandler.class)
public class R196DoorDamageClientMixin {
	@Shadow
	@Final
	private ClientLevel level;

	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "levelEvent", at = @At("HEAD"), cancellable = true)
	private void mite$doorDamage(int eventType, BlockPos pos, int data, CallbackInfo ci) {
		if (eventType != MiteR196DoorDamageEvent.ID) {
			return;
		}

		BlockState state = Block.stateById(data);
		ci.cancel();

		// bfl:155 isWoodenPortal：门 / 栅栏门 / 活板门三族。
		if (!(state.getBlock() instanceof DoorBlock)
			&& !(state.getBlock() instanceof FenceGateBlock)
			&& !(state.getBlock() instanceof TrapDoorBlock)) {
			return;
		}

		// beh:159 setBlockBoundsBasedOnStateAndNeighbors ⇒ 26.3 的 state 形状 AABB（门/活板门随开合变化）。
		AABB box = state.getShape(this.level, pos).bounds();
		RandomSource random = this.level.getRandom();

		for (int i = 0; i < 4; i++) {
			double sx = pos.getX() + box.minX + random.nextFloat() * (box.maxX - box.minX);
			double sy = pos.getY() + box.minY + random.nextFloat() * (box.maxY - box.minY);
			double sz = pos.getZ() + box.minZ + random.nextFloat() * (box.maxZ - box.minZ);
			// beh:166 速度 = (sample - 方块中心)；beh:167-169 x/z 各乘 0.4、y 置 0。
			double mx = (sx - pos.getX() - 0.5D) * 0.4D;
			double mz = (sz - pos.getZ() - 0.5D) * 0.4D;

			TerrainParticle particle = new TerrainParticle(this.level, sx, sy, sz, mx, 0.0D, mz, state, pos);
			this.minecraft.particleEngine.add(particle);
		}
	}
}

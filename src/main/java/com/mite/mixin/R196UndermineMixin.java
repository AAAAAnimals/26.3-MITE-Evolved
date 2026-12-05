package com.mite.mixin;

import com.mite.content.MiteUnderminable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 掏空下落触发点（泥土 {@code anx}/灵魂沙 {@code aqn}，见 {@link MiteUnderminable}）。
 *
 * <ul>
 *   <li>{@code jw:179-193}：玩家破坏方块后对**上方**与**四水平邻**调用 {@code onUnderminedByPlayer} → 接线
 *       {@code Block.playerDestroy} TAIL；</li>
 *   <li>{@code BlockUnderminable.onBlockPlacedMITE:82-84}：玩家放置后 {@code tryToFall} → {@code Block.setPlacedBy} TAIL；</li>
 *   <li>{@code BlockUnderminable.b:86-90}（{@code onEntityWalking}）：踩踏 → {@code Block.stepOn} HEAD。</li>
 * </ul>
 */
@Mixin(Block.class)
public class R196UndermineMixin {
	@Inject(method = "setPlacedBy", at = @At("TAIL"))
	private void mite$undermineOnPlace(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack itemStack,
			CallbackInfo ci) {
		if (level instanceof ServerLevel server && MiteUnderminable.isUnderminable(state)) {
			MiteUnderminable.undermine(server, pos);
		}
	}

	@Inject(method = "stepOn", at = @At("HEAD"))
	private void mite$undermineOnStep(Level level, BlockPos pos, BlockState state, Entity entity, CallbackInfo ci) {
		if (level instanceof ServerLevel server && MiteUnderminable.isUnderminable(state)) {
			MiteUnderminable.undermine(server, pos);
		}
	}
}

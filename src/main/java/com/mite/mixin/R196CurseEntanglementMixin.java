package com.mite.mixin;

import com.mite.content.MiteCurse;
import com.mite.content.MiteEntanglement;
import com.mite.player.MitePlayerData;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * R196 {@code Curse.entanglement}：受诅咒玩家在植物/藤蔓材质方块上移动输入 ×0.4（藤蔓方块 ×0.2）
 * （{@code of.e:1676-1686}）。R196 缩放的是 strafe/forward 输入分量；等价于按同一系数缩放水平移动输入向量。
 *
 * <p>端口注入 {@code Player.travel(Vec3)} 的 {@code input} 参数（玩家覆写了 {@code LivingEntity.travel}）。
 * 仅在受诅咒玩家且脚下方块为植物/藤蔓材质时缩放，其它情况原样返回。
 */
@Mixin(Player.class)
public class R196CurseEntanglementMixin {
	@ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
	private Vec3 mite$curseEntanglement(Vec3 input) {
		Player self = (Player) (Object) this;

		if (!((MitePlayerData) self).mite$hasCurse(MiteCurse.ENTANGLEMENT, true)) {
			return input;
		}

		BlockState feet = self.level().getBlockState(self.blockPosition());

		if (!MiteEntanglement.isPlantsOrVine(feet)) {
			return input;
		}

		float factor = MiteEntanglement.slowDown(feet);
		return new Vec3(input.x * factor, input.y, input.z * factor);
	}
}

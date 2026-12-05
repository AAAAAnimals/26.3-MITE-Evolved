package com.mite.mixin;

import java.util.Random;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 发射器槽位选择的随机源是**方块实体自持的** {@code new Random()}，不是世界随机流。
 *
 * <p>canonical {@code asc.java}：</p>
 * <ul>
 *   <li>{@code :5} {@code private Random c = new Random();} —— 每个发射器方块实体构造时自建
 *       （无种子、不序列化、不随存档恢复，重新加载即重新播种）；</li>
 *   <li>{@code :50-61} {@code j()} 蓄水池抽槽：遍历 9 槽，非空槽才 {@code c.nextInt(var2++)==0}，
 *       命中则记下（{@code var2} 从 1 递增）。</li>
 * </ul>
 *
 * <p>现代 {@code DispenserBlockEntity.getRandomSlot(RandomSource)}（{@code :34-46}）抽槽算法逐句相同，
 * 但随机源是调用方传入的 {@code level.getRandom()}（世界随机）⇒ 与 R196 的独立流、独立播种语义不同。
 * 本 mixin 给每个方块实体补一个 {@code java.util.Random} 并改用它。</p>
 */
@Mixin(DispenserBlockEntity.class)
public abstract class R196DispenserSlotRandomMixin {
	@Unique
	private final Random mite$r196SlotRandom = new Random();

	@Inject(method = "getRandomSlot", at = @At("HEAD"), cancellable = true)
	private void mite$r196GetRandomSlot(RandomSource ignored, CallbackInfoReturnable<Integer> cir) {
		DispenserBlockEntity self = (DispenserBlockEntity) (Object) this;
		int replaceSlot = -1;
		int replaceOdds = 1;

		for (int i = 0; i < self.getContainerSize(); i++) {
			if (!self.getItem(i).isEmpty() && this.mite$r196SlotRandom.nextInt(replaceOdds++) == 0) {
				replaceSlot = i;
			}
		}

		cir.setReturnValue(replaceSlot);
	}
}

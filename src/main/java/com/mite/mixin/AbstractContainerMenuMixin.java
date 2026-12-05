package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mite.content.MiteDataSlotAdder;
import com.mite.content.MiteMenuPlayerContext;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Targets the class that actually declares addDataSlot in 26.3. */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin implements MiteDataSlotAdder {
	@Invoker("addDataSlot")
	protected abstract DataSlot mite$invokeAddDataSlot(DataSlot slot);

	@Override
	public final DataSlot mite$addDataSlot(DataSlot slot) {
		return this.mite$invokeAddDataSlot(slot);
	}

	/**
	 * R196 槽位门控需要玩家上下文（{@code Slot.mayPlace} 无玩家参数），在点击入口捕获。
	 *
	 * <p>用 MixinExtras {@code @WrapMethod} 而不是「HEAD push + RETURN pop」：{@code MiteMenuPlayerContext}
	 * 的 push/pop 是 {@code ThreadLocal.set/remove}（**不是栈语义**，嵌套 push 覆盖外层、pop 直接清空），
	 * 而 HEAD 注入一旦被别的 mixin {@code ci.cancel()}（例如 {@code MiteCraftingTickMixin} 在结果槽点击时
	 * 取消原版取出逻辑），方法提前返回，**RETURN 注入不会触发** ⇒ 过期玩家留在 ThreadLocal 里直到下次点击
	 * 才被覆盖。{@code @WrapMethod} 包住整个方法体，{@code finally} 无论正常返回还是被取消都会执行，push/pop
	 * 严格配平，且不依赖多个 HEAD 注入之间的先后顺序（顺序由 mixin 应用次序决定，不可假设）。
	 *
	 * <p>因为上下文不是栈语义，重入（{@code clicked} 内再触发一次 {@code clicked}）时先快照外层值，退出时
	 * 有外层快照就恢复、没有才清空 ⇒ 嵌套不会丢外层，与「一层 set / 一层 remove」等价。
	 */
	@WrapMethod(method = "clicked")
	private void mite$wrapClickedWithMenuPlayer(int slotIndex, int button, ContainerInput containerInput, Player player,
			Operation<Void> original) {
		Player previous = MiteMenuPlayerContext.get();
		MiteMenuPlayerContext.push(player);
		try {
			original.call(slotIndex, button, containerInput, player);
		} finally {
			if (previous != null) {
				MiteMenuPlayerContext.push(previous);
			} else {
				MiteMenuPlayerContext.pop();
			}
		}
	}
}

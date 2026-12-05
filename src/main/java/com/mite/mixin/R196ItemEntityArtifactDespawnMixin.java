package com.mite.mixin;

import com.mite.content.MiteReferencedBooks;

import net.minecraft.world.entity.item.ItemEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A-195：canonical {@code ss.l_():108-112} 的 6000 tick 过期门带 {@code !ItemStack.isArtifact()} 豁免
 * （{@code ss.java:808-809}，{@code ye.java:1241-1243} 读 {@code is_artifact} 标志）；26.3
 * {@code ItemEntity.tick:189-191} 对 {@code age >= 6000} 无条件 {@code discard()}。
 *
 * <p>端口 artifact 以「带 {@code MiteComponents.REFERENCE_INDEX} 的创世之书」表示
 * （见 {@code MiteItemTooltipMixin:46-47} 的登记），故此处用 {@link MiteReferencedBooks#isReferencedBook}
 * 等价豁免；canonical 的另一半 {@code !dropped_by_player || tournament_type != score} 在端口无对应模式
 * （玩家掉落已由 {@code R196ItemDropDelayMixin:42-55} 把 age 起点设为 -18000，非 score 锦标赛 ⇒ 6000 门同样适用），
 * 不另加分支。
 *
 * <p>字节码依据：{@code javap -v} 中 {@code ItemEntity.tick} 的两处 {@code invokevirtual #131
 * // net/minecraft/world/entity/item/ItemEntity.discard:()V}（空栈分支与 age 分支）。<b>未游戏验证</b>。
 */
@Mixin(ItemEntity.class)
public abstract class R196ItemEntityArtifactDespawnMixin {
	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
	private void mite$r196DespawnGate(ItemEntity self) {
		if (self.getItem().isEmpty() || !MiteReferencedBooks.isReferencedBook(self.getItem())) {
			self.discard();
		}
	}
}
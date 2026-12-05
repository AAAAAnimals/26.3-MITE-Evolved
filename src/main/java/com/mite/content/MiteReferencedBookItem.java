package com.mite.content;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.level.Level;

/**
 * R196 创世之书物品（canonical {@code ItemReferencedBook extends zo}(ItemBook)）——工单 #33。
 *
 * <p>{@code onItemRightClick:16-24}：服务端且为创世之书 → {@code addToReferencedBooksRead}；随后 {@code super}
 * （打开书界面）。端口以 {@link WrittenBookItem} 承载书界面（{@code WRITTEN_BOOK_CONTENT}）。
 */
public class MiteReferencedBookItem extends WrittenBookItem {
	public MiteReferencedBookItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);

		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
				&& MiteReferencedBooks.isReferencedBook(stack)) {
			MiteReferencedBooks.addToReferencedBooksRead(serverPlayer, stack);
		}

		return super.use(level, player, hand);
	}
}

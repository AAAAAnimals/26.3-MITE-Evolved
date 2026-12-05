package com.mite.content;

import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Direct wd:104-139 transaction. Never invokes the host ResultSlot.onTake a second time. */
public final class MiteW10CraftingTake {
    private static final Set<Integer> BOWLS = Set.of(
            25, 26, 910, 911, 932, 933, 934, 950, 953, 959, 960, 961, 967, 968, 970, 971);

    private MiteW10CraftingTake() { }

    public static void take(AbstractCraftingMenu menu, Player player, ItemStack output, int consumption) {
        // ye:528-530: crafted stat then the item callback; ItemCoin:50-51 is that callback.
        output.onCraftedBy(player, output.getCount());
        if (output.getItem() instanceof MiteCoinItem coin) {
            MiteXpSounds.withoutSound(() -> player.giveExperiencePoints(-coin.experienceValue() * output.getCount()));
        }
        if (player instanceof ServerPlayer server) MiteAchievementGrant.onCraft(server, output);
        deliver(player, output.copy());

        var matrix = ((com.mite.mixin.AbstractCraftingMenuAccessor) menu).mite$craftSlots();
        int reclaimed = 0;
        for (int i = 0; i < matrix.getContainerSize(); ++i) {
            ItemStack input = matrix.getItem(i);
            if (input.isEmpty()) continue;
            if (input.getItem() instanceof MiteCoinItem coin) reclaimed += coin.experienceValue();
            ItemStack remainder = containerPeer(input);
            ItemStack component = remainder.isEmpty() ? MiteToolTable.getBlockComponent(input) : ItemStack.EMPTY;
            matrix.removeItem(i, consumption);
            if (!remainder.isEmpty()) {
                // yc.j(ye):770-771 always true; class equality is canonical, not modern Item.getClass.
                if (!sameContainerClass(remainder, output) && !player.getInventory().add(remainder)) {
                    if (matrix.getItem(i).isEmpty()) matrix.setItem(i, remainder);
                    else player.drop(remainder, false, Prediction.PREDICTED);
                }
            } else if (!component.isEmpty()) {
                deliver(player, component);
            }
        }
        if (reclaimed > 0) player.giveExperiencePoints(reclaimed);
    }

    /** ud:449-457 splits oversized output before its inventory-first/drop operation. */
    private static void deliver(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        for (stack = stack.copy(); stack.getCount() > stack.getMaxStackSize();
                stack.shrink(stack.getMaxStackSize())) {
            deliver(player, stack.copyWithCount(stack.getMaxStackSize()));
        }
        if (!player.getInventory().add(stack)) player.drop(stack, false, Prediction.PREDICTED);
    }

    /** ItemVessel:6-15 and yc:133 are the canonical container-item assignments. */
    private static ItemStack containerPeer(ItemStack input) {
        Integer id = MiteW10CraftingClientContext.canonicalItemId(input);
        if (id == null) return ItemStack.EMPTY;
        if (BOWLS.contains(id) && id != 25) return new ItemStack(Items.BOWL);
        if (id == 128) return new ItemStack(Items.GLASS_BOTTLE);
        var metal = MiteAncientMetalBucket.metalOf(input.getItem());
        var content = MiteAncientMetalBucket.contentOf(input.getItem());
        if (metal != null && content != null && content != MiteAncientMetalBucket.Content.EMPTY) {
            return new ItemStack(MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.EMPTY));
        }
        return ItemStack.EMPTY;
    }

    public static boolean sameContainerClass(ItemStack remainder, ItemStack output) {
        String peer = containerClass(remainder);
        return peer != null && peer.equals(containerClass(output));
    }

    private static String containerClass(ItemStack stack) {
        Integer id = MiteW10CraftingClientContext.canonicalItemId(stack);
        if (id == null) return null;
        if (BOWLS.contains(id)) return "ItemBowl";
        if (id == 118) return "wo";
        if (id == 69 || id == 70 || id == 71 || id >= 886 && id <= 903 || id >= 975 && id <= 981) return "wr";
        return null;
    }
}

package com.mite.content;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;

/** we:99-117,143-147 / uy:554-597, scoped to the two MITE crafting containers. */
public final class MiteW10CraftingSlotState {
    private static final Map<Slot, SlotState> SLOTS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<AbstractContainerMenu, MenuState> MENUS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static final class SlotState {
        final WeakReference<AbstractContainerMenu> menu;
        boolean locked;
        SlotState(AbstractContainerMenu menu) { this.menu = new WeakReference<>(menu); }
    }

    private static final class MenuState {
        int[] sizes;
        boolean lockedThisTick;
        boolean unlockNextTick;
    }

    private MiteW10CraftingSlotState() { }

    public static void bind(AbstractContainerMenu menu, Slot slot) {
        if ((menu instanceof InventoryMenu || menu instanceof CraftingMenu) && menu instanceof MiteCraftingTier) {
            SLOTS.put(slot, new SlotState(menu));
            MENUS.computeIfAbsent(menu, ignored -> new MenuState());
        }
    }

    public static boolean isLocked(Slot slot) {
        SlotState state = SLOTS.get(slot);
        return state != null && state.locked;
    }

    public static void setLocked(Slot slot, boolean locked) {
        SlotState state = SLOTS.get(slot);
        if (state == null) return;
        state.locked = locked;
        if (locked) {
            AbstractContainerMenu menu = state.menu.get();
            if (menu != null) MENUS.get(menu).lockedThisTick = true;
        }
    }

    /** Called only from Slot.setChanged; an override that never calls super is untouched. */
    public static void changed(Slot slot) {
        SlotState state = SLOTS.get(slot);
        if (state == null) return;
        AbstractContainerMenu menu = state.menu.get();
        if (!(menu instanceof AbstractCraftingMenu)) return;
        Player player = ((com.mite.mixin.AbstractCraftingMenuAccessor) menu).mite$owner();
        if (player.isCreative()) {
            for (Slot menuSlot : menu.slots) setLocked(menuSlot, false);
            return;
        }
        if (!slot.hasItem()) return;
        if (player.level().isClientSide()) setLocked(slot, true);
        else if (player instanceof ServerPlayer server) MiteW10CraftingSignalPayload.sendUnlock(server);
    }

    /** Mirrors a successful creative catalog SWAP through its bound player-inventory slot. */
    public static void clearCreativeHotbarLock(Player player, int hotbarIndex) {
        if (hotbarIndex < 0 || hotbarIndex > 8) return;
        AbstractContainerMenu menu = player.inventoryMenu;
        if (!(menu instanceof InventoryMenu) || !(menu instanceof MiteCraftingTier)) return;
        for (Slot slot : menu.slots) {
            if (slot.container == player.getInventory() && slot.getContainerSlot() == hotbarIndex) {
                changed(slot);
                return;
            }
        }
    }

    public static void recordSizes(AbstractContainerMenu menu) {
        MenuState state = MENUS.get(menu);
        if (state.sizes == null) state.sizes = new int[menu.slots.size()];
        for (int i = 0; i < state.sizes.length; ++i) state.sizes[i] = menu.slots.get(i).getItem().getCount();
    }

    public static void lockChanged(AbstractContainerMenu menu) {
        MenuState state = MENUS.get(menu);
        for (int i = 0; i < state.sizes.length; ++i) {
            Slot slot = menu.slots.get(i);
            if (slot.getItem().getCount() != state.sizes[i]) setLocked(slot, true);
        }
    }

    public static void unlockNextTick(AbstractContainerMenu menu) {
        MenuState state = MENUS.get(menu);
        if (state != null) state.unlockNextTick = true;
    }

    /** uy:576-584: notification precedes a previously requested unlock in the SAME onUpdate. */
    public static void onUpdate(AbstractContainerMenu menu, Consumer<MiteW10CraftingSignalPayload> sender) {
        MenuState state = MENUS.get(menu);
        if (state == null) return;
        if (state.lockedThisTick) {
            sender.accept(new MiteW10CraftingSignalPayload(MiteW10CraftingSignalPayload.SLOT_LOCKED, 0));
            state.lockedThisTick = false;
        }
        if (state.unlockNextTick) {
            for (Slot slot : menu.slots) setLocked(slot, false);
            state.unlockNextTick = false;
        }
    }
}

package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;

/**
 * Moves a carried Totem of Undying into the offhand using the normal inventory
 * swap action. It never clicks while another screen/container is open.
 */
public final class AutoTotemModule extends Module {
    public final Bool replaceOffhand = add(new Bool("Replace occupied offhand", true));
    public final Mode priority = add(new Mode("Inventory priority", "Hotbar first", "Main inventory first"));
    public final Num delay = add(new Num("Swap delay (ticks)", 2, 0, 20, 1));

    private int waitTicks;

    public AutoTotemModule() {
        super("Auto Totem", "Automatically equips a carried Totem of Undying into your offhand.", Category.COMBAT);
    }

    @Override
    public void onEnable() {
        waitTicks = 0;
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.level == null || mc.gameMode == null || !mc.player.isAlive()) return;
        // Never issue inventory clicks while a chest, crafting screen, or other GUI is open.
        if (mc.screen != null || mc.player.containerMenu != mc.player.inventoryMenu) return;
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
        if (!replaceOffhand.on() && !mc.player.getOffhandItem().isEmpty()) return;

        int slot = findTotemSlot();
        if (slot < 0) return;

        // SWAP button 40 is the offhand swap key; slot is the player-menu slot id.
        mc.gameMode.handleInventoryMouseClick(
                mc.player.inventoryMenu.containerId, slot, 40, ClickType.SWAP, mc.player);
        waitTicks = delay.i();
    }

    private int findTotemSlot() {
        if (priority.is("Main inventory first")) {
            int main = findMainInventoryTotem();
            return main >= 0 ? main : findHotbarTotem();
        }
        int hotbar = findHotbarTotem();
        return hotbar >= 0 ? hotbar : findMainInventoryTotem();
    }

    private int findHotbarTotem() {
        for (int inventorySlot = 0; inventorySlot < 9; inventorySlot++) {
            if (mc.player.getInventory().getItem(inventorySlot).is(Items.TOTEM_OF_UNDYING)) {
                return 36 + inventorySlot;
            }
        }
        return -1;
    }

    private int findMainInventoryTotem() {
        for (int inventorySlot = 9; inventorySlot < 36; inventorySlot++) {
            if (mc.player.getInventory().getItem(inventorySlot).is(Items.TOTEM_OF_UNDYING)) {
                return inventorySlot + 9;
            }
        }
        return -1;
    }
}

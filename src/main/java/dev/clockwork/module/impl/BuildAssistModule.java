package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/** Read-only building helper: counts the selected block item across the inventory. */
public final class BuildAssistModule extends Module {
    public final Bool includeOffhand = add(new Bool("Include offhand", true));
    public final Mode anchor = add(new Mode("HUD position", "Bottom left", "Bottom right", "Top left", "Top right"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));

    public BuildAssistModule() {
        super("Build Assist", "Tracks the selected block and its total carried count; placement stays manual.", Category.PLAYER);
    }

    public ItemStack selectedBlock(Player player) {
        if (player == null) return ItemStack.EMPTY;
        ItemStack held = player.getMainHandItem();
        return !held.isEmpty() && held.getItem() instanceof BlockItem ? held : ItemStack.EMPTY;
    }

    public int countSelectedBlock(Player player) {
        ItemStack held = selectedBlock(player);
        if (player == null || held.isEmpty()) return 0;
        int total = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (!stack.isEmpty() && stack.getItem() == held.getItem()) total += stack.getCount();
        }
        if (includeOffhand.on()) {
            ItemStack offhand = player.getOffhandItem();
            if (!offhand.isEmpty() && offhand.getItem() == held.getItem()) total += offhand.getCount();
        }
        return total;
    }
}

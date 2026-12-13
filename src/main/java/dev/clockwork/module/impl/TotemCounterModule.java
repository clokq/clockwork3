package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Read-only count of totems carried in the player's inventory and offhand. */
public final class TotemCounterModule extends Module {
    public final Bool includeOffhand = add(new Bool("Include offhand", true));
    public final Mode anchor = add(new Mode("HUD position", "Bottom right", "Bottom left", "Top right", "Top left"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));

    public TotemCounterModule() {
        super("Totem Counter", "Counts Totems of Undying in your inventory and optional offhand.", Category.COMBAT);
    }

    public int countTotems(Player player) {
        if (player == null) return 0;
        int total = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.is(Items.TOTEM_OF_UNDYING)) total += stack.getCount();
        }
        if (includeOffhand.on() && player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            total += player.getOffhandItem().getCount();
        }
        return total;
    }
}

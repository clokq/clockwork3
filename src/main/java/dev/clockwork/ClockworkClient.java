package dev.clockwork;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.clockwork.gui.ClickGui;
import dev.clockwork.hud.ClientHud;
import dev.clockwork.module.ModuleManager;
import dev.clockwork.module.impl.CombatHudModule;
import dev.clockwork.util.RenderUtil;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public final class ClockworkClient implements ClientModInitializer {
    public static final String ID = "clockwork";
    public static final Identifier LOGO = Identifier.fromNamespaceAndPath(ID, "logo.png");

    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(ID, "main"));
    private static final KeyMapping OPEN_GUI = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.clockwork.open_gui",
                    com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_SHIFT,
                    KEY_CATEGORY));

    @Override
    public void onInitializeClient() {
        ModuleManager.init();

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (player == Minecraft.getInstance().player) CombatHudModule.recordHit();
            return InteractionResult.PASS;
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "client_hud"),
                (graphics, tickCounter) -> ClientHud.render(graphics));

        ResourceLoader.registerBuiltinPack(Identifier.fromNamespaceAndPath(ID, "clockwork_sky"),
                FabricLoader.getInstance().getModContainer(ID).orElseThrow(),
                Component.literal("CLOCK CLIENT — Clock Sky"), PackActivationType.DEFAULT_ENABLED);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_GUI.consumeClick()) {
                if (client.screen == null && client.level != null) {
                    client.setScreen(new ClickGui());
                }
            }
            ModuleManager.tick();
        });

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            Minecraft client = Minecraft.getInstance();
            Vec3 camera = client.gameRenderer.getMainCamera().position();
            PoseStack matrices = context.matrices();
            matrices.pushPose();
            matrices.translate(-camera.x, -camera.y, -camera.z);
            ModuleManager.render(matrices, context.consumers(), camera);
            RenderUtil.flush();
            matrices.popPose();
        });
    }
}

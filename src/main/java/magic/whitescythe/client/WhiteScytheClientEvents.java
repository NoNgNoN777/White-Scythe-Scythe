package magic.whitescythe.client;

import com.mojang.blaze3d.platform.InputConstants;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.combat.ScytheCooldowns;
import magic.whitescythe.item.WhiteScytheItem;
import magic.whitescythe.network.ParryRequestPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Registers the Parry keybind (default: V, because Iris reloads shaders on R) and the minimalist Hotbar HUD overlay on the client.
 */
public final class WhiteScytheClientEvents {
    public static final KeyMapping PARRY_KEY = new KeyMapping(
            "key.white_scythe.parry",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.white_scythe"
    );

    private static final boolean PLAYER_ANIMATOR_LOADED = ModList.get().isLoaded("playeranimator");

    private WhiteScytheClientEvents() {}

    @EventBusSubscriber(modid = WhiteScytheCore.MOD_ID, value = Dist.CLIENT)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            if (PLAYER_ANIMATOR_LOADED) {
                event.enqueueWork(ParryPlayerAnimator::register);
            }
        }

        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(PARRY_KEY);
        }

        @SubscribeEvent
        public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
            // After the hearts, armor and messages, so the HUD knows how high they reach
            event.registerAbove(VanillaGuiLayers.OVERLAY_MESSAGE, WhiteScytheCore.id("hud"), WhiteScytheHudOverlay.INSTANCE);
        }
    }

    @EventBusSubscriber(modid = WhiteScytheCore.MOD_ID, value = Dist.CLIENT)
    public static final class GameBusEvents {
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) {
                return;
            }
            boolean holdingMainHandScythe = mc.player.getMainHandItem().getItem() instanceof WhiteScytheItem;
            if (PLAYER_ANIMATOR_LOADED && mc.level != null) {
                long now = mc.level.getGameTime();
                for (AbstractClientPlayer player : mc.level.players()) {
                    boolean holdingScythe = player.getMainHandItem().getItem() instanceof WhiteScytheItem;
                    long activeUntil = ScytheCooldowns.of(player).parryActiveUntil();
                    // Allow small gameTime drift on SMP; server clears parryActiveUntil to 0 immediately when window ends
                    boolean parrying = holdingScythe && activeUntil > 0L && now <= activeUntil + 20L;
                    ParryPlayerAnimator.update(player, parrying);
                }
            }
            if (mc.screen != null) {
                return;
            }
            while (PARRY_KEY.consumeClick()) {
                if (holdingMainHandScythe) {
                    PacketDistributor.sendToServer(new ParryRequestPayload());
                }
            }
        }
    }
}

package magic.whitescythe;

import com.mojang.serialization.Codec;
import magic.whitescythe.client.JudgmentCubeRenderer;
import magic.whitescythe.config.WhiteScytheConfig;
import magic.whitescythe.entity.JudgmentCubeEntity;
import magic.whitescythe.item.WhiteScytheItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(WhiteScytheCore.MOD_ID)
public final class WhiteScytheCore {
    public static final String MOD_ID = "white_scythe";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> COMBO_HITS =
            DATA_COMPONENTS.registerComponentType("combo_hits", builder ->
                    builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> COMBO_LAST_TICK =
            DATA_COMPONENTS.registerComponentType("combo_last_tick", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SPENT_CUBES =
            DATA_COMPONENTS.registerComponentType("spent_cubes", builder ->
                    builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> REFORM_AT_TICK =
            DATA_COMPONENTS.registerComponentType("reform_at_tick", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> SLASH_COOLDOWN_UNTIL =
            DATA_COMPONENTS.registerComponentType("slash_cooldown_until", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> JUDGMENT_COOLDOWN_UNTIL =
            DATA_COMPONENTS.registerComponentType("judgment_cooldown_until", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final DeferredItem<WhiteScytheItem> WHITE_SCYTHE =
            ITEMS.register("white_scythe", WhiteScytheItem::new);

    public static final DeferredHolder<EntityType<?>, EntityType<JudgmentCubeEntity>> JUDGMENT_CUBE =
            ENTITY_TYPES.register("judgment_cube", () ->
                    EntityType.Builder.<JudgmentCubeEntity>of(JudgmentCubeEntity::new, MobCategory.MISC)
                            .sized(0.6f, 0.6f)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .noSummon()
                            .fireImmune()
                            .build(id("judgment_cube").toString()));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> WHITE_SCYTHE_TAB =
            CREATIVE_TABS.register("white_scythe_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.white_scythe"))
                    .icon(() -> new ItemStack(WHITE_SCYTHE.get()))
                    .displayItems((params, output) -> output.accept(WHITE_SCYTHE.get()))
                    .build());

    public WhiteScytheCore(IEventBus modEventBus, ModContainer modContainer) {
        DATA_COMPONENTS.register(modEventBus);
        ITEMS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.SERVER, WhiteScytheConfig.SPEC, "whitescythe-server.toml");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @EventBusSubscriber(modid = MOD_ID, value = Dist.CLIENT)
    public static final class ClientModEvents {
        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(JUDGMENT_CUBE.get(), JudgmentCubeRenderer::new);
        }
    }
}

package magic.whitescythe;

import com.mojang.serialization.Codec;
import magic.whitescythe.client.CrystalPillarRenderer;
import magic.whitescythe.client.JudgmentCubeRenderer;
import magic.whitescythe.client.JudgmentDomainRenderer;
import magic.whitescythe.client.OrbitalCrystalRenderer;
import magic.whitescythe.combat.ScytheCooldowns;
import magic.whitescythe.config.WhiteScytheConfig;
import magic.whitescythe.entity.CrystalPillarEntity;
import magic.whitescythe.entity.JudgmentCubeEntity;
import magic.whitescythe.entity.JudgmentDomainEntity;
import magic.whitescythe.entity.OrbitalCrystalEntity;
import magic.whitescythe.item.ScytheTier;
import magic.whitescythe.item.WhiteScytheItem;
import magic.whitescythe.network.DomainStrikePayload;
import magic.whitescythe.network.ParryRequestPayload;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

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
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);

    // Skill cooldowns live on the player and sync to tracking players so Co-op / SMP players see Parry stances
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ScytheCooldowns>> COOLDOWNS =
            ATTACHMENTS.register("cooldowns", () -> AttachmentType.builder(() -> ScytheCooldowns.NONE)
                    .serialize(ScytheCooldowns.CODEC)
                    .sync(ScytheCooldowns.STREAM_CODEC)
                    .build());

    // Tick of the player's last successful parry, used to stop the knockback of that same hit
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> LAST_PARRY_TICK =
            ATTACHMENTS.register("last_parry_tick", () -> AttachmentType.builder(() -> -1L).build());

    // Tick when an Orbital Judgment crystal was last launched, so one Better Combat swing fires at most one crystal
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> LAST_ORBITAL_TICK =
            ATTACHMENTS.register("last_orbital_tick", () -> AttachmentType.builder(() -> -1L).build());

    // Attack strength scale captured right before vanilla resets it in Player.attack (used without Better Combat)
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> LAST_ATTACK_STRENGTH =
            ATTACHMENTS.register("last_attack_strength", () -> AttachmentType.builder(() -> 1.0f).build());

    // Data components synced to client for GeckoLib cube visibility + HUD overlay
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

    // Unused since 1.1.1 (see COOLDOWNS). They stay registered because a scythe saved by 1.1.0 carries them,
    // and an item with an unknown component is lost when the world loads.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> SLASH_COOLDOWN_UNTIL =
            DATA_COMPONENTS.registerComponentType("slash_cooldown_until", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> JUDGMENT_COOLDOWN_UNTIL =
            DATA_COMPONENTS.registerComponentType("judgment_cooldown_until", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> PARRY_ACTIVE_UNTIL =
            DATA_COMPONENTS.registerComponentType("parry_active_until", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> PARRY_COOLDOWN_UNTIL =
            DATA_COMPONENTS.registerComponentType("parry_cooldown_until", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    // 3-Tier Awakening White Scythe items
    public static final DeferredItem<WhiteScytheItem> WHITE_SCYTHE_DORMANT =
            ITEMS.register("white_scythe_dormant", () -> new WhiteScytheItem(ScytheTier.DORMANT));

    public static final DeferredItem<WhiteScytheItem> WHITE_SCYTHE_AWAKENED =
            ITEMS.register("white_scythe_awakened", () -> new WhiteScytheItem(ScytheTier.AWAKENED));

    public static final DeferredItem<WhiteScytheItem> WHITE_SCYTHE =
            ITEMS.register("white_scythe", () -> new WhiteScytheItem(ScytheTier.TRANSCENDENT));

    // Smithing Upgrade Catalysts (recipes/drops configurable via KubeJS or FTB Quests)
    public static final DeferredItem<Item> AWAKENING_CRYSTAL =
            ITEMS.register("awakening_crystal", () -> new Item(new Item.Properties().rarity(Rarity.RARE).stacksTo(16)));

    public static final DeferredItem<Item> TRANSCENDENT_CORE =
            ITEMS.register("transcendent_core", () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant().stacksTo(16)));

    // Entities
    public static final DeferredHolder<EntityType<?>, EntityType<JudgmentCubeEntity>> JUDGMENT_CUBE =
            ENTITY_TYPES.register("judgment_cube", () ->
                    EntityType.Builder.<JudgmentCubeEntity>of(JudgmentCubeEntity::new, MobCategory.MISC)
                            .sized(0.6f, 0.6f)
                            .clientTrackingRange(8)
                            .updateInterval(1)
                            .noSummon()
                            .fireImmune()
                            .build(id("judgment_cube").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<CrystalPillarEntity>> CRYSTAL_PILLAR =
            ENTITY_TYPES.register("crystal_pillar", () ->
                    EntityType.Builder.<CrystalPillarEntity>of(CrystalPillarEntity::new, MobCategory.MISC)
                            .sized(0.5f, 2.2f)
                            .clientTrackingRange(8)
                            .updateInterval(2)
                            .noSummon()
                            .noSave()
                            .fireImmune()
                            .build(id("crystal_pillar").toString()));

    // Tied to a wielder who is present right now, so none of these three survive a reload
    public static final DeferredHolder<EntityType<?>, EntityType<OrbitalCrystalEntity>> ORBITAL_CRYSTAL =
            ENTITY_TYPES.register("orbital_crystal", () ->
                    EntityType.Builder.<OrbitalCrystalEntity>of(OrbitalCrystalEntity::new, MobCategory.MISC)
                            .sized(0.4f, 0.4f)
                            .clientTrackingRange(8)
                            .updateInterval(10)
                            .setShouldReceiveVelocityUpdates(false)
                            .noSummon()
                            .noSave()
                            .fireImmune()
                            .build(id("orbital_crystal").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<JudgmentDomainEntity>> JUDGMENT_DOMAIN =
            ENTITY_TYPES.register("judgment_domain", () ->
                    EntityType.Builder.<JudgmentDomainEntity>of(JudgmentDomainEntity::new, MobCategory.MISC)
                            .sized(0.5f, 0.5f)
                            .clientTrackingRange(10)
                            .updateInterval(20)
                            .setShouldReceiveVelocityUpdates(false)
                            .noSummon()
                            .noSave()
                            .fireImmune()
                            .build(id("judgment_domain").toString()));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> WHITE_SCYTHE_TAB =
            CREATIVE_TABS.register("white_scythe_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.white_scythe"))
                    .icon(() -> new ItemStack(WHITE_SCYTHE.get()))
                    .displayItems((params, output) -> {
                        output.accept(WHITE_SCYTHE_DORMANT.get());
                        output.accept(WHITE_SCYTHE_AWAKENED.get());
                        output.accept(WHITE_SCYTHE.get());
                        output.accept(AWAKENING_CRYSTAL.get());
                        output.accept(TRANSCENDENT_CORE.get());
                    })
                    .build());

    public WhiteScytheCore(IEventBus modEventBus, ModContainer modContainer) {
        DATA_COMPONENTS.register(modEventBus);
        ATTACHMENTS.register(modEventBus);
        ScytheSounds.SOUND_EVENTS.register(modEventBus);
        ITEMS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
        modEventBus.addListener(this::registerPayloads);
        modContainer.registerConfig(ModConfig.Type.SERVER, WhiteScytheConfig.SPEC, "whitescythe-server.toml");
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("2");
        registrar.playToServer(
                ParryRequestPayload.TYPE,
                ParryRequestPayload.STREAM_CODEC,
                ParryRequestPayload::handleServer
        );
        registrar.playToClient(
                DomainStrikePayload.TYPE,
                DomainStrikePayload.STREAM_CODEC,
                DomainStrikePayload::handleClient
        );
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @EventBusSubscriber(modid = MOD_ID, value = Dist.CLIENT)
    public static final class ClientModEvents {
        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(JUDGMENT_CUBE.get(), JudgmentCubeRenderer::new);
            event.registerEntityRenderer(CRYSTAL_PILLAR.get(), CrystalPillarRenderer::new);
            event.registerEntityRenderer(ORBITAL_CRYSTAL.get(), OrbitalCrystalRenderer::new);
            event.registerEntityRenderer(JUDGMENT_DOMAIN.get(), JudgmentDomainRenderer::new);
        }
    }
}

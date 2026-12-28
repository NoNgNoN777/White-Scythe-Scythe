package magic.whitescythe.item;

import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.client.WhiteScytheRenderer;
import magic.whitescythe.combat.AirForgedJudgmentHandler;
import magic.whitescythe.combat.CrescentSlashHandler;
import magic.whitescythe.config.WhiteScytheConfig;
import magic.whitescythe.entity.JudgmentCubeEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.Consumer;

/**
 * White Scythe — Scythe of Judgment (Design #7: Crystalline Air-Forged).
 * - Base stats: Attack Damage 12.0, Attack Speed 1.2, Durability 3000, Better Combat reach 4.0 blocks.
 * - GeckoLib 4.9.6 animated floating crystals + AutoGlowingGeoLayer bloom mask.
 * - Passive (Judgment Mark): Every 3 hits detaches an increasingly larger crystal cube from the blade
 *   to launch & detonate on the target (+8 / +12 / +16 / +20 Special Finisher at 3 / 6 / 9 / 12 hits).
 * - Right-Click: White Crescent Slash (10.0 magic DMG, 14 blocks, 5s CD).
 * - Shift + Right-Click: Air-Forged Judgment (16.0 magic DMG, 5.5 radius, Slowness II 3s, 18s CD).
 */
public class WhiteScytheItem extends SwordItem implements GeoItem {
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation SKILL_SLASH_ANIM = RawAnimation.begin().thenPlay("skill_slash");
    private static final RawAnimation SKILL_JUDGMENT_ANIM = RawAnimation.begin().thenPlay("skill_judgment");
    private static final RawAnimation CRYSTAL_REFORM_ANIM = RawAnimation.begin().thenPlay("crystal_reform");

    private static final DustParticleOptions AMBIENT_WHITE =
            new DustParticleOptions(new Vector3f(0.95f, 0.99f, 1.0f), 0.65f);
    private static final DustParticleOptions AMBIENT_CYAN =
            new DustParticleOptions(new Vector3f(0.55f, 0.90f, 1.0f), 0.6f);

    public static final Tier WHITE_SCYTHE_TIER = new Tier() {
        @Override
        public int getUses() {
            return 3000;
        }

        @Override
        public float getSpeed() {
            return 9.0f;
        }

        @Override
        public float getAttackDamageBonus() {
            // Player base attack damage is 1.0; SwordItem adds tier bonus + item bonus.
            // 1.0 (base) + 0.0 (tier) + 11.0 (item bonus) = 12.0 total Attack Damage.
            return 0.0f;
        }

        @Override
        public TagKey<Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
        }

        @Override
        public int getEnchantmentValue() {
            return 18;
        }

        @Override
        public @NotNull Ingredient getRepairIngredient() {
            return Ingredient.of(Items.AMETHYST_SHARD, Items.QUARTZ, Items.NETHER_STAR);
        }
    };

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public WhiteScytheItem() {
        // Player base attack speed is 4.0; -2.8f gives 1.2 Attack Speed.
        super(WHITE_SCYTHE_TIER, new Item.Properties()
                .rarity(Rarity.EPIC)
                .fireResistant()
                .attributes(SwordItem.createAttributes(WHITE_SCYTHE_TIER, 11, -2.8f)));
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    // ------------------------------------------------------------------
    // GeckoLib 4.9.6 Setup
    // ------------------------------------------------------------------
    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private WhiteScytheRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new WhiteScytheRenderer();
                }
                return this.renderer;
            }
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle", 0, state -> {
            state.getController().setAnimation(IDLE_ANIM);
            return PlayState.CONTINUE;
        }));
        controllers.add(new AnimationController<>(this, "skill", 2, state -> PlayState.STOP)
                .triggerableAnim("skill_slash", SKILL_SLASH_ANIM)
                .triggerableAnim("skill_judgment", SKILL_JUDGMENT_ANIM)
                .triggerableAnim("crystal_reform", CRYSTAL_REFORM_ANIM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ------------------------------------------------------------------
    // Passive: Judgment Mark (3 / 6 / 9 / 12 hits escalating crystal cubes)
    // ------------------------------------------------------------------
    @Override
    public boolean hurtEnemy(@NotNull ItemStack stack, @NotNull LivingEntity target, @NotNull LivingEntity attacker) {
        boolean result = super.hurtEnemy(stack, target, attacker);

        if (!attacker.level().isClientSide
                && attacker.level() instanceof ServerLevel serverLevel
                && attacker instanceof Player player) {

            long now = serverLevel.getGameTime();
            long lastTick = stack.getOrDefault(WhiteScytheCore.COMBO_LAST_TICK.get(), 0L);
            int timeoutTicks = WhiteScytheConfig.PASSIVE_COMBO_TIMEOUT_SECONDS.get() * 20;

            int hits = stack.getOrDefault(WhiteScytheCore.COMBO_HITS.get(), 0);
            if (lastTick > 0 && now - lastTick > timeoutTicks) {
                hits = 0;
                stack.set(WhiteScytheCore.SPENT_CUBES.get(), 0);
                stack.set(WhiteScytheCore.REFORM_AT_TICK.get(), 0L);
            }

            hits++;
            stack.set(WhiteScytheCore.COMBO_LAST_TICK.get(), now);

            if (hits == 3 || hits == 6 || hits == 9 || hits == 12 || hits == 15) {
                int tier = hits / 3; // 1, 2, 3, 4, 5
                double bonusDmg = switch (tier) {
                    case 1 -> WhiteScytheConfig.PASSIVE_STAGE1_DAMAGE.get();
                    case 2 -> WhiteScytheConfig.PASSIVE_STAGE2_DAMAGE.get();
                    case 3 -> WhiteScytheConfig.PASSIVE_STAGE3_DAMAGE.get();
                    case 4 -> WhiteScytheConfig.PASSIVE_STAGE4_DAMAGE.get();
                    default -> WhiteScytheConfig.PASSIVE_STAGE5_DAMAGE.get();
                };

                // Detach crystal cube from the scythe blade and launch it into the target!
                stack.set(WhiteScytheCore.SPENT_CUBES.get(), tier);
                JudgmentCubeEntity.launch(serverLevel, player, target, tier, (float) bonusDmg);

                long animId = GeoItem.getOrAssignId(stack, serverLevel);
                if (tier >= 5) {
                    // 15th hit: Final Judgment Special Finisher! Reset hit counter & schedule crystal reform in 1.1s.
                    stack.set(WhiteScytheCore.COMBO_HITS.get(), 0);
                    stack.set(WhiteScytheCore.REFORM_AT_TICK.get(), now + 22L);
                    triggerAnim(player, animId, "skill", "skill_judgment");
                    player.displayClientMessage(
                            Component.translatable("message.white_scythe.combo_finisher",
                                    formatNum(bonusDmg)).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                            true);
                } else {
                    stack.set(WhiteScytheCore.COMBO_HITS.get(), hits);
                    triggerAnim(player, animId, "skill", "skill_slash");
                    player.displayClientMessage(
                            Component.translatable("message.white_scythe.combo_stage",
                                    hits, formatNum(bonusDmg)).withStyle(ChatFormatting.WHITE),
                            true);
                }
            } else {
                stack.set(WhiteScytheCore.COMBO_HITS.get(), hits);
                float chargePitch = 1.22f + (hits % 3) * 0.16f + (hits / 3) * 0.05f;
                serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, chargePitch);
                serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.PLAYERS, 0.5f, chargePitch + 0.15f);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------
    // Active Skills: Right-Click & Shift + Right-Click
    // ------------------------------------------------------------------
    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }

        ServerLevel serverLevel = (ServerLevel) level;
        long now = serverLevel.getGameTime();
        long animId = GeoItem.getOrAssignId(stack, serverLevel);
        EquipmentSlot slot = (hand == InteractionHand.MAIN_HAND) ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;

        if (player.isShiftKeyDown()) {
            long readyAt = stack.getOrDefault(WhiteScytheCore.JUDGMENT_COOLDOWN_UNTIL.get(), 0L);
            if (!player.getAbilities().instabuild && now < readyAt) {
                int secsLeft = (int) Math.ceil((readyAt - now) / 20.0);
                player.displayClientMessage(
                        Component.translatable("message.white_scythe.cooldown",
                                Component.translatable("tooltip.white_scythe.shift_right_click.title"),
                                secsLeft).withStyle(ChatFormatting.RED),
                        true);
                return InteractionResultHolder.fail(stack);
            }

            AirForgedJudgmentHandler.cast(serverLevel, player);
            triggerAnim(player, animId, "skill", "skill_judgment");
            player.swing(hand, true);

            int cdTicks = WhiteScytheConfig.AIR_FORGED_JUDGMENT_COOLDOWN_SECONDS.get() * 20;
            if (!player.getAbilities().instabuild && cdTicks > 0) {
                stack.set(WhiteScytheCore.JUDGMENT_COOLDOWN_UNTIL.get(), now + cdTicks);
                // Short 0.5s global anti-spam cooldown so Right-Click (5s) remains usable independently
                player.getCooldowns().addCooldown(this, 10);
            }
            stack.hurtAndBreak(3, player, slot);
            return InteractionResultHolder.success(stack);
        } else {
            long readyAt = stack.getOrDefault(WhiteScytheCore.SLASH_COOLDOWN_UNTIL.get(), 0L);
            if (!player.getAbilities().instabuild && now < readyAt) {
                int secsLeft = (int) Math.ceil((readyAt - now) / 20.0);
                player.displayClientMessage(
                        Component.translatable("message.white_scythe.cooldown",
                                Component.translatable("tooltip.white_scythe.right_click.title"),
                                secsLeft).withStyle(ChatFormatting.RED),
                        true);
                return InteractionResultHolder.fail(stack);
            }

            CrescentSlashHandler.cast(serverLevel, player);
            triggerAnim(player, animId, "skill", "skill_slash");
            player.swing(hand, true);

            int cdTicks = WhiteScytheConfig.CRESCENT_SLASH_COOLDOWN_SECONDS.get() * 20;
            if (!player.getAbilities().instabuild && cdTicks > 0) {
                stack.set(WhiteScytheCore.SLASH_COOLDOWN_UNTIL.get(), now + cdTicks);
                // Short 0.5s global anti-spam cooldown so Shift+Right-Click (18s) remains usable independently
                player.getCooldowns().addCooldown(this, 10);
            }
            stack.hurtAndBreak(1, player, slot);
            return InteractionResultHolder.success(stack);
        }
    }

    // ------------------------------------------------------------------
    // Tick: Crystal Reform + Ambient White-Cyan Particles
    // ------------------------------------------------------------------
    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity entity,
                              int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        if (!(entity instanceof Player player)) {
            return;
        }

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            long now = serverLevel.getGameTime();
            int spent = stack.getOrDefault(WhiteScytheCore.SPENT_CUBES.get(), 0);
            if (spent > 0) {
                long reformAt = stack.getOrDefault(WhiteScytheCore.REFORM_AT_TICK.get(), 0L);
                long lastHit = stack.getOrDefault(WhiteScytheCore.COMBO_LAST_TICK.get(), 0L);
                int timeoutTicks = WhiteScytheConfig.PASSIVE_COMBO_TIMEOUT_SECONDS.get() * 20;

                boolean finisherReformReady = (reformAt > 0 && now >= reformAt);
                boolean timedOut = (reformAt == 0 && lastHit > 0 && now - lastHit > timeoutTicks);

                if (finisherReformReady || timedOut) {
                    stack.set(WhiteScytheCore.SPENT_CUBES.get(), 0);
                    stack.set(WhiteScytheCore.COMBO_HITS.get(), 0);
                    stack.set(WhiteScytheCore.REFORM_AT_TICK.get(), 0L);

                    long animId = GeoItem.getOrAssignId(stack, serverLevel);
                    triggerAnim(player, animId, "skill", "crystal_reform");
                    serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85f, 1.35f);
                    serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.75f);
                    serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.65f, 1.6f);
                    if (finisherReformReady) {
                        player.displayClientMessage(
                                Component.translatable("message.white_scythe.crystals_reformed")
                                        .withStyle(ChatFormatting.AQUA),
                                true);
                    }
                }
            }
        } else if (level.isClientSide && (isSelected || player.getOffhandItem() == stack)) {
            // Soft ambient crystalline glints drifting off the scythe when held
            if (WhiteScytheConfig.getOrDefault(WhiteScytheConfig.AMBIENT_PARTICLES_ENABLED) && player.tickCount % 4 == 0) {
                Vec3 look = player.getLookAngle().normalize();
                Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
                if (right.lengthSqr() > 1.0e-4) {
                    right = right.normalize();
                } else {
                    right = new Vec3(1.0, 0.0, 0.0);
                }
                double side = (player.getOffhandItem() == stack && !isSelected) ? -0.45 : 0.45;
                Vec3 p = player.getEyePosition()
                        .add(look.scale(0.55 + level.random.nextDouble() * 0.45))
                        .add(right.scale(side + (level.random.nextDouble() - 0.5) * 0.35))
                        .add(0.0, -0.15 + level.random.nextDouble() * 0.45, 0.0);

                if (level.random.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, 0.0, 0.015, 0.0);
                } else {
                    level.addParticle(level.random.nextBoolean() ? AMBIENT_WHITE : AMBIENT_CYAN,
                            p.x, p.y, p.z, 0.0, 0.01, 0.0);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Tooltip Lore & Skill Breakdown (TH / EN)
    // ------------------------------------------------------------------
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.white_scythe.subtitle")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.white_scythe.lore")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));

        int combo = stack.getOrDefault(WhiteScytheCore.COMBO_HITS.get(), 0);
        if (combo > 0) {
            tooltip.add(Component.translatable("tooltip.white_scythe.combo", combo)
                    .withStyle(ChatFormatting.WHITE));
        }

        tooltip.add(Component.empty());
        if (flag.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.white_scythe.passive.title")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("tooltip.white_scythe.passive.desc")
                    .withStyle(ChatFormatting.WHITE));

            tooltip.add(Component.translatable("tooltip.white_scythe.right_click.title")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("tooltip.white_scythe.right_click.desc",
                            formatNum(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.CRESCENT_SLASH_DAMAGE)),
                            formatNum(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.CRESCENT_SLASH_RANGE)),
                            WhiteScytheConfig.getOrDefault(WhiteScytheConfig.CRESCENT_SLASH_COOLDOWN_SECONDS))
                    .withStyle(ChatFormatting.WHITE));

            tooltip.add(Component.translatable("tooltip.white_scythe.shift_right_click.title")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("tooltip.white_scythe.shift_right_click.desc",
                            formatNum(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.AIR_FORGED_JUDGMENT_DAMAGE)),
                            formatNum(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.AIR_FORGED_JUDGMENT_RADIUS)),
                            WhiteScytheConfig.getOrDefault(WhiteScytheConfig.AIR_FORGED_JUDGMENT_COOLDOWN_SECONDS))
                    .withStyle(ChatFormatting.WHITE));
        } else {
            tooltip.add(Component.translatable("tooltip.white_scythe.hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static String formatNum(double val) {
        return (val == Math.floor(val)) ? Integer.toString((int) val) : String.format("%.1f", val);
    }
}

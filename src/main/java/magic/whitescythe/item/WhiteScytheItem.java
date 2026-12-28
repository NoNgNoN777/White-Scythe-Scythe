package magic.whitescythe.item;

import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.client.WhiteScytheRenderer;
import magic.whitescythe.combat.AirForgedJudgmentHandler;
import magic.whitescythe.combat.CrescentSlashHandler;
import magic.whitescythe.combat.ScytheCooldowns;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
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
 * Supports 3 Awakening Tiers:
 *  - Tier 1 (Dormant): Starter (7.0 DMG, 800 dur, Passive Stages 1-2, Parry 60% DR +1 hit)
 *  - Tier 2 (Awakened): Mid-Game (9.5 DMG, 1800 dur, Passive Stages 1-5, Crescent Slash, Parry 100% +3 hits)
 *  - Tier 3 (Transcendent): Endgame (12.0 DMG, 3000 dur, All skills + Air-Forged Judgment + Recall Burst + Pillars + Overcharge)
 */
public class WhiteScytheItem extends SwordItem implements GeoItem {
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation SKILL_SLASH_ANIM = RawAnimation.begin().thenPlay("skill_slash");
    private static final RawAnimation SKILL_JUDGMENT_ANIM = RawAnimation.begin().thenPlay("skill_judgment");
    private static final RawAnimation CRYSTAL_REFORM_ANIM = RawAnimation.begin().thenPlay("crystal_reform");
    private static final RawAnimation PARRY_STANCE_ANIM = RawAnimation.begin().thenPlay("parry_stance");

    private static final DustParticleOptions AMBIENT_WHITE =
            new DustParticleOptions(new Vector3f(0.95f, 0.99f, 1.0f), 0.65f);
    private static final DustParticleOptions AMBIENT_CYAN =
            new DustParticleOptions(new Vector3f(0.55f, 0.90f, 1.0f), 0.6f);
    private static final DustParticleOptions OVERCHARGE_CYAN =
            new DustParticleOptions(new Vector3f(0.35f, 0.92f, 1.0f), 1.05f);

    private final ScytheTier scytheTier;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public WhiteScytheItem(ScytheTier scytheTier) {
        super(scytheTier.asVanillaTier(), createProperties(scytheTier));
        this.scytheTier = scytheTier;
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    private static Item.Properties createProperties(ScytheTier tier) {
        // Player base attack damage = 1.0, base attack speed = 4.0
        ItemAttributeModifiers modifiers = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(BASE_ATTACK_DAMAGE_ID, tier.attackDamage - 1.0,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(BASE_ATTACK_SPEED_ID, tier.attackSpeed - 4.0,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();

        Item.Properties props = new Item.Properties()
                .rarity(tier.rarity)
                .durability(tier.durability)
                .attributes(modifiers);
        if (tier == ScytheTier.TRANSCENDENT) {
            props.fireResistant();
        }
        return props;
    }

    public ScytheTier getScytheTier() {
        return this.scytheTier;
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
                .triggerableAnim("crystal_reform", CRYSTAL_REFORM_ANIM)
                .triggerableAnim("parry_stance", PARRY_STANCE_ANIM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ------------------------------------------------------------------
    // Passive: Judgment Mark (Tier 1: Stages 1-2, Tier 2/3: Stages 1-5)
    // ------------------------------------------------------------------
    @Override
    public boolean hurtEnemy(@NotNull ItemStack stack, @NotNull LivingEntity target, @NotNull LivingEntity attacker) {
        boolean result = super.hurtEnemy(stack, target, attacker);
        if (!attacker.level().isClientSide
                && attacker.level() instanceof ServerLevel serverLevel
                && attacker instanceof Player player
                // Better Combat strikes every target of a swing in the same tick; one swing is one hit
                && stack.getOrDefault(WhiteScytheCore.COMBO_LAST_TICK.get(), 0L) != serverLevel.getGameTime()) {
            awardComboHits(stack, serverLevel, player, target, 1, false);
        }
        return result;
    }

    /**
     * Awards combo hits from melee strikes (+1) or Perfect Parries (+1 / +3).
     * Automatically triggers crystal cube detachment & detonation whenever a 3-hit threshold is crossed.
     */
    public void awardComboHits(ItemStack stack, ServerLevel serverLevel, Player player,
                               @Nullable LivingEntity target, int amount, boolean fromParry) {
        if (amount <= 0) {
            return;
        }
        long now = serverLevel.getGameTime();
        long lastTick = stack.getOrDefault(WhiteScytheCore.COMBO_LAST_TICK.get(), 0L);
        int timeoutTicks = WhiteScytheConfig.PASSIVE_COMBO_TIMEOUT_SECONDS.get() * 20;

        int hits = stack.getOrDefault(WhiteScytheCore.COMBO_HITS.get(), 0);
        if (lastTick > 0 && now - lastTick > timeoutTicks) {
            hits = 0;
            stack.set(WhiteScytheCore.SPENT_CUBES.get(), 0);
            stack.set(WhiteScytheCore.REFORM_AT_TICK.get(), 0L);
        } else if (stack.getOrDefault(WhiteScytheCore.REFORM_AT_TICK.get(), 0L) > 0) {
            // Striking again right after the finisher starts the next cycle with a full blade
            reformCrystals(stack, serverLevel, player);
        }

        int prevStage = hits / 3;
        int maxHits = this.scytheTier.maxComboHits();
        hits = Math.min(maxHits, hits + amount);
        stack.set(WhiteScytheCore.COMBO_LAST_TICK.get(), now);

        int newStage = hits / 3;
        if (newStage > prevStage) {
            int stage = Math.min(this.scytheTier.maxPassiveStages, newStage);
            double bonusDmg = getStageDamage(stage);

            if (target != null && target.isAlive()) {
                stack.set(WhiteScytheCore.SPENT_CUBES.get(), stage);
                JudgmentCubeEntity.launch(serverLevel, player, target, stage, (float) bonusDmg);

                long animId = GeoItem.getOrAssignId(stack, serverLevel);
                if (stage >= this.scytheTier.maxPassiveStages) {
                    stack.set(WhiteScytheCore.COMBO_HITS.get(), 0);
                    stack.set(WhiteScytheCore.REFORM_AT_TICK.get(), now + 22L);
                    triggerAnim(player, animId, "skill",
                            stage >= 5 ? "skill_judgment" : "skill_slash");
                    if (stage >= 5) {
                        player.displayClientMessage(
                                Component.translatable("message.white_scythe.combo_finisher",
                                        formatNum(bonusDmg)).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                                true);
                    } else {
                        player.displayClientMessage(
                                Component.translatable("message.white_scythe.combo_stage",
                                        hits, maxHits, formatNum(bonusDmg)).withStyle(ChatFormatting.WHITE),
                                true);
                    }
                } else {
                    stack.set(WhiteScytheCore.COMBO_HITS.get(), hits);
                    triggerAnim(player, animId, "skill", "skill_slash");
                    if (!fromParry) {
                        player.displayClientMessage(
                                Component.translatable("message.white_scythe.combo_stage",
                                        hits, maxHits, formatNum(bonusDmg)).withStyle(ChatFormatting.WHITE),
                                true);
                    }
                }
            } else {
                // Parried a ranged/non-entity source: hold combo at (stage*3 - 1) so next melee strike detonates immediately
                stack.set(WhiteScytheCore.COMBO_HITS.get(), Math.max(1, stage * 3 - 1));
            }
        } else {
            stack.set(WhiteScytheCore.COMBO_HITS.get(), hits);
            if (!fromParry && target != null) {
                float chargePitch = 1.22f + (hits % 3) * 0.16f + (hits / 3) * 0.05f;
                serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, chargePitch);
                serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.PLAYERS, 0.5f, chargePitch + 0.15f);
            }
        }
    }

    private double getStageDamage(int stage) {
        if (this.scytheTier == ScytheTier.DORMANT) {
            return (stage == 1)
                    ? WhiteScytheConfig.DORMANT_STAGE1_DAMAGE.get()
                    : WhiteScytheConfig.DORMANT_STAGE2_DAMAGE.get();
        }
        return switch (stage) {
            case 1 -> WhiteScytheConfig.PASSIVE_STAGE1_DAMAGE.get();
            case 2 -> WhiteScytheConfig.PASSIVE_STAGE2_DAMAGE.get();
            case 3 -> WhiteScytheConfig.PASSIVE_STAGE3_DAMAGE.get();
            case 4 -> WhiteScytheConfig.PASSIVE_STAGE4_DAMAGE.get();
            default -> WhiteScytheConfig.PASSIVE_STAGE5_DAMAGE.get();
        };
    }

    /** Crystals Air-Forged Judgment can call back. After the finisher they are already on their way home. */
    public static int recallableCubes(ItemStack stack) {
        return stack.getOrDefault(WhiteScytheCore.REFORM_AT_TICK.get(), 0L) > 0
                ? 0
                : stack.getOrDefault(WhiteScytheCore.SPENT_CUBES.get(), 0);
    }

    private void reformCrystals(ItemStack stack, ServerLevel level, Player player) {
        stack.set(WhiteScytheCore.SPENT_CUBES.get(), 0);
        stack.set(WhiteScytheCore.REFORM_AT_TICK.get(), 0L);

        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "skill", "crystal_reform");
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85f, 1.35f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.75f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.65f, 1.6f);
    }

    // ------------------------------------------------------------------
    // Active Skills: Right-Click & Shift + Right-Click (Recall Burst!)
    // ------------------------------------------------------------------
    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ScytheCooldowns cooldowns = ScytheCooldowns.of(player);
        if (level.isClientSide) {
            // Passing on an unavailable skill lets the other hand act (shield, food, torch)
            return isSkillReady(player, cooldowns, level.getGameTime())
                    ? InteractionResultHolder.sidedSuccess(stack, true)
                    : InteractionResultHolder.pass(stack);
        }

        // With something in the other hand, a right-click is probably meant for that: do not nag
        boolean explain = hand == InteractionHand.OFF_HAND || player.getOffhandItem().isEmpty();
        ServerLevel serverLevel = (ServerLevel) level;
        long now = serverLevel.getGameTime();
        long animId = GeoItem.getOrAssignId(stack, serverLevel);
        EquipmentSlot slot = (hand == InteractionHand.MAIN_HAND) ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;

        if (player.isShiftKeyDown()) {
            if (!this.scytheTier.hasAirForgedJudgment) {
                if (explain) {
                    player.displayClientMessage(
                            Component.translatable("message.white_scythe.locked_tier", 3)
                                    .withStyle(ChatFormatting.GRAY),
                            true);
                }
                return InteractionResultHolder.pass(stack);
            }

            long readyAt = cooldowns.judgmentUntil();
            if (!player.getAbilities().instabuild && now < readyAt) {
                if (explain) {
                    int secsLeft = (int) Math.ceil((readyAt - now) / 20.0);
                    player.displayClientMessage(
                            Component.translatable("message.white_scythe.cooldown",
                                    Component.translatable("tooltip.white_scythe.shift_right_click.title"),
                                    secsLeft).withStyle(ChatFormatting.RED),
                            true);
                }
                return InteractionResultHolder.pass(stack);
            }

            // Recall Burst: pull back all spent blade crystals for +20% damage per crystal!
            int spent = recallableCubes(stack);
            if (spent > 0) {
                stack.set(WhiteScytheCore.SPENT_CUBES.get(), 0);
                stack.set(WhiteScytheCore.COMBO_HITS.get(), 0);
                stack.set(WhiteScytheCore.REFORM_AT_TICK.get(), 0L);
            }

            AirForgedJudgmentHandler.cast(serverLevel, player, spent);
            triggerAnim(player, animId, "skill", "skill_judgment");
            player.swing(hand, true);

            int cdTicks = WhiteScytheConfig.AIR_FORGED_JUDGMENT_COOLDOWN_SECONDS.get() * 20;
            if (!player.getAbilities().instabuild && cdTicks > 0) {
                cooldowns.withJudgmentUntil(now + cdTicks).saveTo(player);
                player.getCooldowns().addCooldown(this, 10);
            }
            stack.hurtAndBreak(3, player, slot);
            return InteractionResultHolder.success(stack);
        } else {
            if (!this.scytheTier.hasCrescentSlash) {
                if (explain) {
                    player.displayClientMessage(
                            Component.translatable("message.white_scythe.locked_tier", 2)
                                    .withStyle(ChatFormatting.GRAY),
                            true);
                }
                return InteractionResultHolder.pass(stack);
            }

            long readyAt = cooldowns.slashUntil();
            if (!player.getAbilities().instabuild && now < readyAt) {
                if (explain) {
                    int secsLeft = (int) Math.ceil((readyAt - now) / 20.0);
                    player.displayClientMessage(
                            Component.translatable("message.white_scythe.cooldown",
                                    Component.translatable("tooltip.white_scythe.right_click.title"),
                                    secsLeft).withStyle(ChatFormatting.RED),
                            true);
                }
                return InteractionResultHolder.pass(stack);
            }

            CrescentSlashHandler.cast(serverLevel, player);
            triggerAnim(player, animId, "skill", "skill_slash");
            player.swing(hand, true);

            int cdTicks = WhiteScytheConfig.CRESCENT_SLASH_COOLDOWN_SECONDS.get() * 20;
            if (!player.getAbilities().instabuild && cdTicks > 0) {
                cooldowns.withSlashUntil(now + cdTicks).saveTo(player);
                player.getCooldowns().addCooldown(this, 10);
            }
            stack.hurtAndBreak(1, player, slot);
            return InteractionResultHolder.success(stack);
        }
    }

    private boolean isSkillReady(Player player, ScytheCooldowns cooldowns, long now) {
        boolean judgment = player.isShiftKeyDown();
        if (!(judgment ? this.scytheTier.hasAirForgedJudgment : this.scytheTier.hasCrescentSlash)) {
            return false;
        }
        return player.getAbilities().instabuild
                || now >= (judgment ? cooldowns.judgmentUntil() : cooldowns.slashUntil());
    }

    // ------------------------------------------------------------------
    // Tick: Crystal Reform + Ambient & Overcharge Aura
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

            // Check crystal reform (after finisher or combo timeout)
            int spent = stack.getOrDefault(WhiteScytheCore.SPENT_CUBES.get(), 0);
            int hits = stack.getOrDefault(WhiteScytheCore.COMBO_HITS.get(), 0);
            if (spent > 0 || hits > 0) {
                long reformAt = stack.getOrDefault(WhiteScytheCore.REFORM_AT_TICK.get(), 0L);
                long lastHit = stack.getOrDefault(WhiteScytheCore.COMBO_LAST_TICK.get(), 0L);
                int timeoutTicks = WhiteScytheConfig.PASSIVE_COMBO_TIMEOUT_SECONDS.get() * 20;

                if (reformAt > 0 && now >= reformAt) {
                    reformCrystals(stack, serverLevel, player);
                    player.displayClientMessage(
                            Component.translatable("message.white_scythe.crystals_reformed")
                                    .withStyle(ChatFormatting.AQUA),
                            true);
                } else if (reformAt == 0 && lastHit > 0 && now - lastHit > timeoutTicks) {
                    stack.set(WhiteScytheCore.COMBO_HITS.get(), 0);
                    if (spent > 0) {
                        reformCrystals(stack, serverLevel, player);
                    }
                }
            }
        } else if (level.isClientSide && (isSelected || player.getOffhandItem() == stack)) {
            if (!WhiteScytheConfig.getOrDefault(WhiteScytheConfig.AMBIENT_PARTICLES_ENABLED)) {
                return;
            }
            int combo = stack.getOrDefault(WhiteScytheCore.COMBO_HITS.get(), 0);
            boolean overcharged = this.scytheTier.hasOverchargeAura && combo >= 12;

            // Overcharge Aura (hits 12-14): dense swirling cyan-white energy around the player!
            if (overcharged && player.tickCount % 2 == 0) {
                double angle = (player.tickCount * 0.45);
                double ox = player.getX() + Math.cos(angle) * 0.95;
                double oz = player.getZ() + Math.sin(angle) * 0.95;
                double oy = player.getY() + 0.6 + Math.sin(angle * 0.7) * 0.55;
                level.addParticle(OVERCHARGE_CYAN, ox, oy, oz, 0.0, 0.03, 0.0);
                if (player.tickCount % 4 == 0) {
                    level.addParticle(ParticleTypes.END_ROD,
                            player.getX() - Math.cos(angle) * 0.85,
                            player.getY() + 1.1,
                            player.getZ() - Math.sin(angle) * 0.85,
                            0.0, 0.04, 0.0);
                }
            }

            // Ambient blade glints (stronger on Awakened / Transcendent, subtle on Dormant)
            int interval = (this.scytheTier == ScytheTier.DORMANT) ? 8 : 4;
            if (player.tickCount % interval == 0) {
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

                if (level.random.nextInt(3) == 0 && this.scytheTier != ScytheTier.DORMANT) {
                    level.addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, 0.0, 0.015, 0.0);
                } else {
                    level.addParticle(level.random.nextBoolean() ? AMBIENT_WHITE : AMBIENT_CYAN,
                            p.x, p.y, p.z, 0.0, 0.01, 0.0);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Tooltip Lore & Tier Breakdown (TH / EN, safe on dedicated servers)
    // ------------------------------------------------------------------
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        String tierKey = "tooltip.white_scythe.tier." + this.scytheTier.name().toLowerCase();
        tooltip.add(Component.translatable(tierKey).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.white_scythe.lore")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));

        int combo = stack.getOrDefault(WhiteScytheCore.COMBO_HITS.get(), 0);
        if (combo > 0) {
            tooltip.add(Component.translatable("tooltip.white_scythe.combo", combo, this.scytheTier.maxComboHits())
                    .withStyle(ChatFormatting.WHITE));
        }

        tooltip.add(Component.empty());
        if (flag.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.white_scythe.passive.title")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltip.add((this.scytheTier == ScytheTier.DORMANT
                    ? Component.translatable("tooltip.white_scythe.passive.desc_dormant",
                            configNum(WhiteScytheConfig.DORMANT_STAGE1_DAMAGE),
                            configNum(WhiteScytheConfig.DORMANT_STAGE2_DAMAGE))
                    : Component.translatable("tooltip.white_scythe.passive.desc",
                            configNum(WhiteScytheConfig.PASSIVE_STAGE1_DAMAGE),
                            configNum(WhiteScytheConfig.PASSIVE_STAGE2_DAMAGE),
                            configNum(WhiteScytheConfig.PASSIVE_STAGE3_DAMAGE),
                            configNum(WhiteScytheConfig.PASSIVE_STAGE4_DAMAGE),
                            configNum(WhiteScytheConfig.PASSIVE_STAGE5_DAMAGE)))
                    .withStyle(ChatFormatting.WHITE));

            tooltip.add(Component.translatable("tooltip.white_scythe.parry.title",
                            Component.keybind("key.white_scythe.parry"))
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltip.add(Component.translatable(
                    this.scytheTier == ScytheTier.DORMANT
                            ? "tooltip.white_scythe.parry.desc_dormant"
                            : (this.scytheTier == ScytheTier.AWAKENED
                                    ? "tooltip.white_scythe.parry.desc_awakened"
                                    : "tooltip.white_scythe.parry.desc_transcendent"))
                    .withStyle(ChatFormatting.WHITE));

            if (this.scytheTier.hasCrescentSlash) {
                tooltip.add(Component.translatable("tooltip.white_scythe.right_click.title")
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                tooltip.add(Component.translatable("tooltip.white_scythe.right_click.desc",
                                formatNum(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.CRESCENT_SLASH_DAMAGE)),
                                formatNum(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.CRESCENT_SLASH_RANGE)),
                                WhiteScytheConfig.getOrDefault(WhiteScytheConfig.CRESCENT_SLASH_COOLDOWN_SECONDS))
                        .withStyle(ChatFormatting.WHITE));
            }

            if (this.scytheTier.hasAirForgedJudgment) {
                tooltip.add(Component.translatable("tooltip.white_scythe.shift_right_click.title")
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                tooltip.add(Component.translatable("tooltip.white_scythe.shift_right_click.desc",
                                formatNum(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.AIR_FORGED_JUDGMENT_DAMAGE)),
                                formatNum(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.AIR_FORGED_JUDGMENT_RADIUS)),
                                WhiteScytheConfig.getOrDefault(WhiteScytheConfig.AIR_FORGED_JUDGMENT_COOLDOWN_SECONDS))
                        .withStyle(ChatFormatting.WHITE));
            }
        } else {
            tooltip.add(Component.translatable("tooltip.white_scythe.hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static String configNum(ModConfigSpec.DoubleValue value) {
        return formatNum(WhiteScytheConfig.getOrDefault(value));
    }

    private static String formatNum(double val) {
        return (val == Math.floor(val)) ? Integer.toString((int) val) : String.format("%.1f", val);
    }
}

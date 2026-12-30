package magic.whitescythe.combat;

import magic.whitescythe.ScytheSounds;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.config.WhiteScytheConfig;
import magic.whitescythe.item.ScytheTier;
import magic.whitescythe.item.WhiteScytheItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoItem;

import java.util.List;
import java.util.Locale;

/**
 * Handles the White Scythe Parry system (default key: V).
 * - Only attacks can be parried: a hit from a creature or a projectile, not falls, fire, poison or hunger.
 * - Short parry window (~0.4s / 8 ticks):
 *   - Perfect Parry: blocks damage (60% Tier 1, 100% Tier 2/3), prevents knockback,
 *     refreshes combo timer, grants combo hits (+1 Tier 1, +3 Tier 2/3 with instant crystal counter!),
 *     and triggers Counter Shockwave on Tier 2/3.
 *   - Whiffed Parry: applies longer cooldown when window expires without blocking.
 */
@EventBusSubscriber(modid = WhiteScytheCore.MOD_ID)
public final class ParryHandler {
    private static final DustParticleOptions PARRY_WHITE =
            new DustParticleOptions(new Vector3f(0.98f, 0.99f, 1.0f), 1.45f);
    private static final DustParticleOptions PARRY_CYAN =
            new DustParticleOptions(new Vector3f(0.45f, 0.92f, 1.0f), 1.35f);

    private ParryHandler() {}

    public static void tryActivateParry(ServerPlayer player) {
        ItemStack stack = findHeldScythe(player);
        if (stack.isEmpty() || !(stack.getItem() instanceof WhiteScytheItem scythe)) {
            return;
        }

        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        ScytheCooldowns raw = ScytheCooldowns.of(player);
        ScytheCooldowns cooldowns = raw.sanitize(now);
        if (cooldowns != raw) {
            cooldowns.saveTo(player);
        }
        long cdUntil = cooldowns.parryUntil();
        long activeUntil = cooldowns.parryActiveUntil();

        if (activeUntil > 0L) {
            if (now < activeUntil) {
                return; // Already in parry window
            }
            // Window expired before PlayerTickEvent.Post ran: apply whiff cooldown immediately to prevent infinite parry
            cooldowns = endParry(player, cooldowns, now, WhiteScytheConfig.PARRY_WHIFF_COOLDOWN_SECONDS.get());
            cdUntil = cooldowns.parryUntil();
        }
        if (!player.getAbilities().instabuild && now < cdUntil) {
            double secs = Math.max(0.1, (cdUntil - now) / 20.0);
            player.displayClientMessage(
                    Component.translatable("message.white_scythe.parry_cooldown",
                            String.format(Locale.ROOT, "%.1f", secs)).withStyle(ChatFormatting.RED),
                    true);
            return;
        }

        int windowTicks = WhiteScytheConfig.PARRY_WINDOW_TICKS.get();
        cooldowns.withParry(cdUntil, now + windowTicks).saveTo(player);

        long animId = GeoItem.getOrAssignId(stack, level);
        scythe.triggerAnim(player, animId, "skill", "parry_stance");

        // Guard stance sound + protective arc in front of player
        ScytheSounds.play(level, player.position(), ScytheSounds.PARRY_GUARD, 1.0f, 1.0f);

        spawnGuardArc(level, player);
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getAmount() <= 0.0f) {
            return;
        }
        if (!isParryable(event.getSource(), player)) {
            return;
        }

        ItemStack stack = findHeldScythe(player);
        if (stack.isEmpty() || !(stack.getItem() instanceof WhiteScytheItem scythe)) {
            return;
        }

        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        ScytheCooldowns cooldowns = ScytheCooldowns.of(player);
        if (cooldowns.parryActiveUntil() == 0L || now >= cooldowns.parryActiveUntil()) {
            return;
        }

        // PERFECT PARRY!
        ScytheTier tier = scythe.getScytheTier();
        endParry(player, cooldowns, now, WhiteScytheConfig.PARRY_SUCCESS_COOLDOWN_SECONDS.get());
        player.setData(WhiteScytheCore.LAST_PARRY_TICK, now);

        if (tier.parryDamageReduction >= 1.0f) {
            event.setCanceled(true);
        } else {
            event.setAmount(event.getAmount() * (1.0f - tier.parryDamageReduction));
        }

        ScytheSounds.play(level, player.position(), ScytheSounds.PARRY_PERFECT, 1.4f, 1.0f);

        // Flash + burst particles
        Vec3 pos = player.getEyePosition().add(player.getLookAngle().scale(0.9));
        level.sendParticles(ParticleTypes.FLASH, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(PARRY_WHITE, pos.x, pos.y, pos.z, 18, 0.45, 0.45, 0.45, 0.0);
        level.sendParticles(PARRY_CYAN, pos.x, pos.y, pos.z, 16, 0.55, 0.45, 0.55, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 12, 0.35, 0.35, 0.35, 0.14);

        // Only counter-launch directly at a valid target within clear line of sight and 32 blocks
        Entity sourceEntity = event.getSource().getEntity();
        LivingEntity attacker = (sourceEntity instanceof LivingEntity le
                && SkillTargeting.canAffect(player, le)
                && le.distanceToSqr(player) <= 32.0 * 32.0
                && SkillTargeting.canReach(level, player.getEyePosition(), le)) ? le : null;

        int bonusHits = tier == ScytheTier.DORMANT
                ? 1
                : WhiteScytheConfig.PARRY_COMBO_BONUS_HITS.get();

        boolean showedFinisher = scythe.awardComboHits(stack, level, player, attacker, bonusHits, true);

        // Awakened and Transcendent: Counter Shockwave pushes back nearby enemies
        if (tier.parryCounterWave) {
            Vec3 origin = player.position();
            ScytheSounds.play(level, origin, ScytheSounds.PARRY_SHOCKWAVE, 1.2f, 1.0f);
            double waveRadius = 4.0;
            for (int i = 0; i < 28; i++) {
                double angle = (Math.PI * 2.0 * i) / 28.0;
                level.sendParticles(PARRY_CYAN,
                        origin.x + Math.cos(angle) * waveRadius,
                        origin.y + 0.9,
                        origin.z + Math.sin(angle) * waveRadius,
                        1, 0.04, 0.05, 0.04, 0.0);
            }
            AABB box = new AABB(origin, origin).inflate(waveRadius, 2.5, waveRadius);
            List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> SkillTargeting.canAffect(player, e)
                            && SkillTargeting.canReach(level, player.getEyePosition(), e));
            for (LivingEntity foe : nearby) {
                Vec3 away = foe.position().subtract(origin);
                if (away.lengthSqr() > 1.0e-4) {
                    Vec3 push = away.normalize().scale(0.85);
                    foe.push(push.x, 0.28, push.z);
                    // Required so ServerPlayer recipients receive the knockback velocity packet in PvP
                    foe.hurtMarked = true;
                }
            }
        }

        if (!showedFinisher) {
            player.displayClientMessage(
                    Component.translatable("message.white_scythe.parry_success", bonusHits)
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    true);
        }
    }

    /** The game pushes the victim after the damage event, so the parried hit's knockback is stopped here. */
    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && parriedThisTick(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExplosionKnockback(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof ServerPlayer player && parriedThisTick(player)) {
            event.setKnockbackVelocity(Vec3.ZERO);
        }
    }

    /** A parry window that ran out without blocking anything costs the longer cooldown. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ScytheCooldowns raw = ScytheCooldowns.of(player);
        long now = player.serverLevel().getGameTime();
        ScytheCooldowns cooldowns = raw.sanitize(now);
        if (cooldowns != raw) {
            cooldowns.saveTo(player);
        }
        if (cooldowns.parryActiveUntil() > 0L && now >= cooldowns.parryActiveUntil()) {
            endParry(player, cooldowns, now, WhiteScytheConfig.PARRY_WHIFF_COOLDOWN_SECONDS.get());
        }
    }

    private static ScytheCooldowns endParry(ServerPlayer player, ScytheCooldowns cooldowns, long now, int seconds) {
        ScytheCooldowns updated = cooldowns.withParry(
                player.getAbilities().instabuild ? 0L : now + seconds * 20L, 0L);
        updated.saveTo(player);
        return updated;
    }

    private static boolean parriedThisTick(ServerPlayer player) {
        return player.getData(WhiteScytheCore.LAST_PARRY_TICK) == player.serverLevel().getGameTime();
    }

    private static boolean isParryable(DamageSource source, ServerPlayer player) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypes.THORNS)) {
            return false;
        }
        Entity attacker = source.getEntity();
        return attacker != null ? attacker != player : source.getDirectEntity() instanceof Projectile;
    }

    public static ItemStack findHeldScythe(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        return main.getItem() instanceof WhiteScytheItem ? main : ItemStack.EMPTY;
    }

    private static void spawnGuardArc(ServerLevel level, ServerPlayer player) {
        Vec3 forward = player.getLookAngle().normalize();
        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() > 1.0e-4) {
            right = right.normalize();
        } else {
            right = new Vec3(1.0, 0.0, 0.0);
        }
        Vec3 center = player.getEyePosition().add(forward.scale(0.95)).add(0.0, -0.2, 0.0);
        for (int i = -3; i <= 3; i++) {
            double frac = i / 3.0;
            Vec3 pt = center.add(right.scale(frac * 0.85)).add(0.0, (1.0 - frac * frac) * 0.25, 0.0);
            level.sendParticles(i % 2 == 0 ? PARRY_WHITE : PARRY_CYAN, pt.x, pt.y, pt.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }
}

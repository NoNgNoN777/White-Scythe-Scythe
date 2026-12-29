package magic.whitescythe.combat;

import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.config.WhiteScytheConfig;
import magic.whitescythe.entity.JudgmentDomainEntity;
import magic.whitescythe.entity.OrbitalCrystalEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Damage rules of the Transcendent scythe:
 * - Transcendent Resonance: with at least one crystal in orbit the wielder takes 20% less and deals 20% more damage.
 * - Judgment Domain: foes standing in the domain take 15% more damage from every source, allies' hits included.
 */
@EventBusSubscriber(modid = WhiteScytheCore.MOD_ID)
public final class TranscendentCombatHandler {
    private TranscendentCombatHandler() {}

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        // The void and /kill are not softened
        if (event.getEntity() instanceof Player player && !player.level().isClientSide
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && OrbitalCrystalEntity.hasResonance(player)) {
            event.setAmount(event.getAmount() * (1.0f - WhiteScytheConfig.ORBITAL_DAMAGE_REDUCTION.get().floatValue()));
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        float multiplier = 1.0f;
        if (event.getSource().getEntity() instanceof Player attacker && attacker != target
                && OrbitalCrystalEntity.hasResonance(attacker)) {
            multiplier *= 1.0f + WhiteScytheConfig.ORBITAL_DAMAGE_BONUS.get().floatValue();
        }
        // Two overlapping domains do not stack
        if (JudgmentDomainEntity.isJudged(target)) {
            multiplier *= 1.0f + WhiteScytheConfig.DOMAIN_VULNERABILITY.get().floatValue();
        }
        if (multiplier != 1.0f) {
            event.setNewDamage(event.getNewDamage() * multiplier);
        }
    }

    /** Captures vanilla swing charge right before Player.attack resets it. */
    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide) {
            player.setData(WhiteScytheCore.LAST_ATTACK_STRENGTH, player.getAttackStrengthScale(0.5f));
        }
    }

    /** Pulls orbiting crystals along when the wielder teleports or dashes far ahead (checked periodically to save TPS). */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel serverLevel
                && (player.tickCount % 10 == 0 || player.distanceToSqr(player.xo, player.yo, player.zo) > 16.0)) {
            OrbitalCrystalEntity.snapIfFar(serverLevel, player);
        }
    }
}

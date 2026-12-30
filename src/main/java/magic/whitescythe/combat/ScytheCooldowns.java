package magic.whitescythe.combat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.config.WhiteScytheConfig;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/**
 * Skill timers of one player, in game time. They belong to the player rather than the scythe,
 * so carrying a second scythe does not skip a cooldown. Synced to that player for the HUD.
 */
public record ScytheCooldowns(long slashUntil, long judgmentUntil, long parryUntil, long parryActiveUntil) {
    public static final ScytheCooldowns NONE = new ScytheCooldowns(0L, 0L, 0L, 0L);

    // Do not persist parryActiveUntil to disk so relogging mid-window cannot trigger a 6s whiff cooldown
    public static final Codec<ScytheCooldowns> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("slash_until", 0L).forGetter(ScytheCooldowns::slashUntil),
            Codec.LONG.optionalFieldOf("judgment_until", 0L).forGetter(ScytheCooldowns::judgmentUntil),
            Codec.LONG.optionalFieldOf("parry_until", 0L).forGetter(ScytheCooldowns::parryUntil)
    ).apply(instance, (slash, judgment, parry) -> new ScytheCooldowns(slash, judgment, parry, 0L)));

    public static final StreamCodec<ByteBuf, ScytheCooldowns> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, ScytheCooldowns::slashUntil,
            ByteBufCodecs.VAR_LONG, ScytheCooldowns::judgmentUntil,
            ByteBufCodecs.VAR_LONG, ScytheCooldowns::parryUntil,
            ByteBufCodecs.VAR_LONG, ScytheCooldowns::parryActiveUntil,
            ScytheCooldowns::new);

    public static ScytheCooldowns of(Player player) {
        return player.getData(WhiteScytheCore.COOLDOWNS);
    }

    public void saveTo(Player player) {
        player.setData(WhiteScytheCore.COOLDOWNS, this);
    }

    public ScytheCooldowns withSlashUntil(long tick) {
        return new ScytheCooldowns(tick, judgmentUntil, parryUntil, parryActiveUntil);
    }

    public ScytheCooldowns withJudgmentUntil(long tick) {
        return new ScytheCooldowns(slashUntil, tick, parryUntil, parryActiveUntil);
    }

    public ScytheCooldowns withParry(long until, long activeUntil) {
        return new ScytheCooldowns(slashUntil, judgmentUntil, until, activeUntil);
    }

    /** Clears timers stuck far in the future after moving a player save or rolling back world gameTime. */
    public ScytheCooldowns sanitize(long now) {
        long slashMax = now + WhiteScytheConfig.getOrDefault(WhiteScytheConfig.CRESCENT_SLASH_COOLDOWN_SECONDS) * 20L + 100L;
        long judgeCd = Math.max(
                WhiteScytheConfig.getOrDefault(WhiteScytheConfig.AIR_FORGED_JUDGMENT_COOLDOWN_SECONDS),
                WhiteScytheConfig.getOrDefault(WhiteScytheConfig.DOMAIN_COOLDOWN_SECONDS));
        long judgeMax = now + judgeCd * 20L + 100L;
        long parryCd = Math.max(
                WhiteScytheConfig.getOrDefault(WhiteScytheConfig.PARRY_SUCCESS_COOLDOWN_SECONDS),
                WhiteScytheConfig.getOrDefault(WhiteScytheConfig.PARRY_WHIFF_COOLDOWN_SECONDS));
        long parryMax = now + parryCd * 20L + 100L;
        long activeMax = now + WhiteScytheConfig.getOrDefault(WhiteScytheConfig.PARRY_WINDOW_TICKS) + 100L;

        long s = slashUntil > slashMax ? 0L : slashUntil;
        long j = judgmentUntil > judgeMax ? 0L : judgmentUntil;
        long p = parryUntil > parryMax ? 0L : parryUntil;
        long a = parryActiveUntil > activeMax ? 0L : parryActiveUntil;
        if (s == slashUntil && j == judgmentUntil && p == parryUntil && a == parryActiveUntil) {
            return this;
        }
        return new ScytheCooldowns(s, j, p, a);
    }
}

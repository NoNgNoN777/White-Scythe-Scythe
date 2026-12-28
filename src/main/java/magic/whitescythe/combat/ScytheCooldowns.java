package magic.whitescythe.combat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import magic.whitescythe.WhiteScytheCore;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/**
 * Skill timers of one player, in game time. They belong to the player rather than the scythe,
 * so carrying a second scythe does not skip a cooldown. Synced to that player for the HUD.
 */
public record ScytheCooldowns(long slashUntil, long judgmentUntil, long parryUntil, long parryActiveUntil) {
    public static final ScytheCooldowns NONE = new ScytheCooldowns(0L, 0L, 0L, 0L);

    public static final Codec<ScytheCooldowns> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("slash_until", 0L).forGetter(ScytheCooldowns::slashUntil),
            Codec.LONG.optionalFieldOf("judgment_until", 0L).forGetter(ScytheCooldowns::judgmentUntil),
            Codec.LONG.optionalFieldOf("parry_until", 0L).forGetter(ScytheCooldowns::parryUntil),
            Codec.LONG.optionalFieldOf("parry_active_until", 0L).forGetter(ScytheCooldowns::parryActiveUntil)
    ).apply(instance, ScytheCooldowns::new));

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
}

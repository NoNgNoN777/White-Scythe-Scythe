package magic.whitescythe.network;

import io.netty.buffer.ByteBuf;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.entity.JudgmentDomainEntity;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Server -> Client visual event sent when a Judgment Domain erodes targets on its periodic tick,
 * so nearby players see the domain's floating crystal shards dart into the struck targets.
 */
public record DomainStrikePayload(int domainId, List<Integer> targetIds) implements CustomPacketPayload {
    public static final Type<DomainStrikePayload> TYPE =
            new Type<>(WhiteScytheCore.id("domain_strike"));

    public static final StreamCodec<ByteBuf, DomainStrikePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DomainStrikePayload::domainId,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(JudgmentDomainEntity.SHARDS)), DomainStrikePayload::targetIds,
            DomainStrikePayload::new);

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(DomainStrikePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() != null
                    && context.player().level().getEntity(payload.domainId()) instanceof JudgmentDomainEntity domain) {
                domain.triggerShardStrikes(payload.targetIds());
            }
        });
    }
}

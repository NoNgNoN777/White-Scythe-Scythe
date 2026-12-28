package magic.whitescythe.network;

import io.netty.buffer.ByteBuf;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.combat.ParryHandler;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Client -> Server packet sent when the player presses the White Scythe Parry keybind (default: V).
 */
public record ParryRequestPayload() implements CustomPacketPayload {
    public static final Type<ParryRequestPayload> TYPE =
            new Type<>(WhiteScytheCore.id("parry_request"));

    public static final StreamCodec<ByteBuf, ParryRequestPayload> STREAM_CODEC =
            StreamCodec.unit(new ParryRequestPayload());

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ParryRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                ParryHandler.tryActivateParry(serverPlayer);
            }
        });
    }
}

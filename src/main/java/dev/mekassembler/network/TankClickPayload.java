package dev.mekassembler.network;

import dev.mekassembler.MekAssembler;
import dev.mekassembler.tile.TileEntityAssembler;
import io.netty.buffer.ByteBuf;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: the player clicked a tank in the Assembler GUI while holding a container (bucket, Mekanism tank, ...)
 * on the cursor. tank: 0/1 = fluid input, 2/3 = chemical input, 4 = fluid output, 5 = chemical output.
 */
public record TankClickPayload(int tank, boolean rightClick) implements CustomPacketPayload {

    public static final Type<TankClickPayload> TYPE = new Type<>(MekAssembler.rl("tank_click"));
    public static final StreamCodec<ByteBuf, TankClickPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TankClickPayload::tank,
            ByteBufCodecs.BOOL, TankClickPayload::rightClick,
            TankClickPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(TankClickPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof MekanismTileContainer<?> container
                    && container.stillValid(player)
                    && container.getTileEntity() instanceof TileEntityAssembler tile) {
                tile.handleTankClick(player, payload.tank(), payload.rightClick());
            }
        });
    }
}

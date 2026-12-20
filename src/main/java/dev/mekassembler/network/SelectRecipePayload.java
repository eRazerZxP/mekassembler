package dev.mekassembler.network;

import dev.mekassembler.MekAssembler;
import dev.mekassembler.tile.TileEntityAssembler;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: recipe chosen in the selection bar (empty = back to automatic). */
public record SelectRecipePayload(Optional<ResourceLocation> recipe) implements CustomPacketPayload {

    public static final Type<SelectRecipePayload> TYPE = new Type<>(MekAssembler.rl("select_recipe"));
    public static final StreamCodec<ByteBuf, SelectRecipePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), SelectRecipePayload::recipe,
            SelectRecipePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SelectRecipePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof MekanismTileContainer<?> container
                    && container.stillValid(player)
                    && container.getTileEntity() instanceof TileEntityAssembler tile) {
                tile.setSelectedRecipe(payload.recipe().orElse(null));
            }
        });
    }
}

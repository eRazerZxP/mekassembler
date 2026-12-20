package dev.mekassembler.network;

import dev.mekassembler.MekAssembler;
import dev.mekassembler.recipe.RecipeCache;
import dev.mekassembler.tile.TileEntityAssembler;
import io.netty.buffer.ByteBuf;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: "put the ingredients for this recipe from my inventory into the open Assembler"
 * (JEI "+" button, with shift as often as possible).
 */
public record FillRecipePayload(ResourceLocation recipe, boolean max) implements CustomPacketPayload {

    public static final Type<FillRecipePayload> TYPE = new Type<>(MekAssembler.rl("fill_recipe"));
    public static final StreamCodec<ByteBuf, FillRecipePayload> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, FillRecipePayload::recipe,
            ByteBufCodecs.BOOL, FillRecipePayload::max,
            FillRecipePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(TYPE, CODEC, FillRecipePayload::handle)
                .playToServer(TankClickPayload.TYPE, TankClickPayload.CODEC, TankClickPayload::handle)
                .playToServer(SelectRecipePayload.TYPE, SelectRecipePayload.CODEC, SelectRecipePayload::handle);
    }

    private static void handle(FillRecipePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof MekanismTileContainer<?> container
                    && container.stillValid(player)
                    && container.getTileEntity() instanceof TileEntityAssembler tile) {
                RecipeCache.get(player.level()).recipes().stream()
                        .filter(h -> h.id().equals(payload.recipe()))
                        .findFirst()
                        .ifPresent(h -> tile.fillFromPlayer(player, h, payload.max()));
            }
        });
    }
}

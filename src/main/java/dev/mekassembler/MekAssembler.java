package dev.mekassembler;

import com.mojang.logging.LogUtils;
import dev.mekassembler.network.FillRecipePayload;
import dev.mekassembler.recipe.RecipeCache;
import dev.mekassembler.registry.AssemblerBlocks;
import dev.mekassembler.registry.AssemblerContainerTypes;
import dev.mekassembler.registry.AssemblerTileEntityTypes;
import dev.mekassembler.registry.ModRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.slf4j.Logger;

@Mod(MekAssembler.MODID)
public class MekAssembler {

    public static final String MODID = "mekassembler";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MekAssembler(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, AssemblerConfig.SPEC);

        // Mekanism registrations (block + item with Mekanism attachments, tile, container)
        AssemblerBlocks.BLOCKS.register(modBus);
        AssemblerTileEntityTypes.TILE_ENTITY_TYPES.register(modBus);
        AssemblerContainerTypes.CONTAINER_TYPES.register(modBus);
        // Recipe type, serializer, creative tab
        ModRegistries.register(modBus);

        // Networking (JEI "+" button, recipe selection, tank clicks)
        modBus.addListener(FillRecipePayload::register);

        // /reload, KubeJS reload, server join -> clear recipe caches
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> RecipeCache.invalidateAll());
    }

    public static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}

package dev.mekassembler.client;

import dev.mekassembler.MekAssembler;
import dev.mekassembler.recipe.RecipeCache;
import dev.mekassembler.registry.AssemblerContainerTypes;
import mekanism.client.ClientRegistrationUtil;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * Client events. NeoForge routes every event to the right bus automatically
 * (mod bus for RegisterMenuScreensEvent, game bus for RecipesUpdatedEvent).
 */
@EventBusSubscriber(modid = MekAssembler.MODID, value = Dist.CLIENT)
public final class ClientSetup {

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        ClientRegistrationUtil.registerScreen(event, AssemblerContainerTypes.ASSEMBLER, GuiAssembler::new);
    }

    @SubscribeEvent
    public static void onRecipesUpdated(RecipesUpdatedEvent event) {
        RecipeCache.invalidateAll();
    }

    private ClientSetup() {}
}

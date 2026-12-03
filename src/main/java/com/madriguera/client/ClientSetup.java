package com.madriguera.client;

import com.madriguera.MadrigueraMod;
import com.madriguera.Reg;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = MadrigueraMod.MODID, bus = Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Reg.NUTRIA, NutriaRenderer::new);
        e.registerEntityRenderer(Reg.SEAT, NoopRenderer::new);
        e.registerEntityRenderer(Reg.MUCHACHA, MuchachaRenderer::new);
        e.registerEntityRenderer(Reg.IKER, IkerRenderer::new);
        e.registerEntityRenderer(Reg.ANSELMO, AnselmoRenderer::new);
        e.registerBlockEntityRenderer(Reg.FARO_BE, FaroBeamRenderer::new);
    }

    @SubscribeEvent
    public static void hud(AddGuiOverlayLayersEvent e) {
        e.getLayeredDraw().add(ForgeLayeredDraw.PRE_SLEEP_STACK, Reg.id("luz_fuego"), FxDirector::firelight);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(NutriaModel.LAYER, NutriaModel::createLayer);
        e.registerLayerDefinition(MuchachaModel.LAYER, MuchachaModel::createLayer);
        e.registerLayerDefinition(AnselmoModel.LAYER, AnselmoModel::createLayer);
    }
}

package com.madriguera.client;

import com.madriguera.MadrigueraMod;
import com.madriguera.Reg;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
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
        e.registerEntityRenderer(Reg.BIGOTES, BigotesRenderer::new);
        e.registerEntityRenderer(Reg.KI_BALL, KiBlastRenderer::new);
    }

    /** La ira sobre las dos skins de jugador (ancha y fina). */
    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void playerLayers(EntityRenderersEvent.AddLayers e) {
        for (PlayerSkin.Model skin : e.getSkins()) {
            if (e.getPlayerSkin(skin) instanceof LivingEntityRenderer<?, ?> r) {
                var pr = (LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) r;
                pr.addLayer(new RageLayer(pr, e.getEntityModels()));
                pr.addLayer(new ScarfLayer(pr, e.getEntityModels()));
            }
        }
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(KiKeys.KI);
    }

    @SubscribeEvent
    public static void hud(AddGuiOverlayLayersEvent e) {
        e.getLayeredDraw().add(ForgeLayeredDraw.PRE_SLEEP_STACK, Reg.id("luz_fuego"), FxDirector::firelight);
        e.getLayeredDraw().add(ForgeLayeredDraw.PRE_SLEEP_STACK, Reg.id("ki_destello"), KiFx::hud);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(NutriaModel.LAYER, NutriaModel::createLayer);
        e.registerLayerDefinition(MuchachaModel.LAYER, MuchachaModel::createLayer);
        e.registerLayerDefinition(AnselmoModel.LAYER, AnselmoModel::createLayer);
        e.registerLayerDefinition(BigotesModel.LAYER, BigotesModel::createLayer);
        e.registerLayerDefinition(RageLayer.LAYER, RageLayer::createLayer);
        e.registerLayerDefinition(ScarfLayer.LAYER, ScarfLayer::createLayer);
    }
}

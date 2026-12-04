package com.madriguera.client;

import com.madriguera.entity.KiBlastEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Una rafaga de ki: capas de luz que se suman (nucleo blanco; azul la tuya, dorada la del abuelo), y tiemblan un poco. */
public class KiBlastRenderer extends EntityRenderer<KiBlastEntity> {
    public KiBlastRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(KiBlastEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        float r = e.size() * (1.0F + 0.12F * Mth.sin((e.tickCount + pt) * 1.7F));
        Vec3 c = new Vec3(0.0, 0.25, 0.0);
        boolean you = e.fromPlayer();
        Cinematic.sphere(vc, ps.last().pose(), c, r * 0.5F, 1.0F, 1.0F, 1.0F, 0.95F);
        Cinematic.sphere(vc, ps.last().pose(), c, r * 0.85F, you ? 0.55F : 1.0F, you ? 0.85F : 0.85F, you ? 1.0F : 0.3F, 0.55F);
        Cinematic.sphere(vc, ps.last().pose(), c, r * 1.4F, you ? 0.2F : 1.0F, you ? 0.45F : 0.55F, you ? 1.0F : 0.05F, 0.22F);
        super.render(e, yaw, pt, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(KiBlastEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}

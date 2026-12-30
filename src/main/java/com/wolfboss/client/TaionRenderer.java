package com.wolfboss.client;

import com.wolfboss.entity.TaionEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class TaionRenderer extends GeoEntityRenderer<TaionEntity> {
    public TaionRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new TaionModel());
        this.shadowRadius = 2.0F;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}

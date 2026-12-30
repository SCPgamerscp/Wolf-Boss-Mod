package com.wolfboss.client;

import com.wolfboss.entity.DeerKingEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class DeerKingRenderer extends GeoEntityRenderer<DeerKingEntity> {
    public DeerKingRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new DeerKingModel());
        this.shadowRadius = 2.2F;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}

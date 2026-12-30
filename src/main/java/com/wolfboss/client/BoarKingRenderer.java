package com.wolfboss.client;

import com.wolfboss.entity.BoarKingEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class BoarKingRenderer extends GeoEntityRenderer<BoarKingEntity> {
    public BoarKingRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new BoarKingModel());
        this.shadowRadius = 1.7F;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}

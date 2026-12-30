package com.wolfboss.client;

import com.wolfboss.entity.WolfBossEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class WolfBossRenderer extends GeoEntityRenderer<WolfBossEntity> {
    public WolfBossRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new WolfBossModel());
        this.shadowRadius = 2.0F;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}

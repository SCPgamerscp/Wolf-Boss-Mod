package com.wolfboss.client;

import com.wolfboss.entity.WolfShockwaveEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

public class WolfShockwaveRenderer extends EntityRenderer<WolfShockwaveEntity> {
    public WolfShockwaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(WolfShockwaveEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}

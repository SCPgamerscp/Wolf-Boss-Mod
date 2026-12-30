package com.wolfboss.client;

import com.wolfboss.entity.HolyOrbEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

public class HolyOrbRenderer extends EntityRenderer<HolyOrbEntity> {
    public HolyOrbRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(HolyOrbEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}

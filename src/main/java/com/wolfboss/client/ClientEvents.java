package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.HoglinRenderer;
import net.minecraft.client.renderer.entity.PolarBearRenderer;
import net.minecraft.client.renderer.entity.WitherSkeletonRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WolfBossMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WolfBossMod.WOLF_BOSS.get(), WolfBossRenderer::new);
        event.registerEntityRenderer(WolfBossMod.PACK_WOLF.get(), PackWolfRenderer::new);
        event.registerEntityRenderer(WolfBossMod.WOLF_SHOCKWAVE.get(), WolfShockwaveRenderer::new);
        event.registerEntityRenderer(WolfBossMod.DEER_KING.get(), DeerKingRenderer::new);
        event.registerEntityRenderer(WolfBossMod.DEER_MINION.get(), DeerMinionRenderer::new);
        event.registerEntityRenderer(WolfBossMod.HOLY_ORB.get(), HolyOrbRenderer::new);
        event.registerEntityRenderer(WolfBossMod.BOAR_KING.get(), BoarKingRenderer::new);
        event.registerEntityRenderer(WolfBossMod.GUARD_HOGLIN.get(), HoglinRenderer::new);
        event.registerEntityRenderer(WolfBossMod.STORM_BOULDER.get(), StormBoulderRenderer::new);
        event.registerEntityRenderer(WolfBossMod.GRAVEHOUND.get(), GravehoundRenderer::new);
        event.registerEntityRenderer(WolfBossMod.GRAVEHOUND_WITHER_SKELETON.get(), WitherSkeletonRenderer::new);
        event.registerEntityRenderer(WolfBossMod.SOUL_CHAIN.get(), SoulChainRenderer::new);
        event.registerEntityRenderer(WolfBossMod.SOUL_BOLT.get(), SoulBoltRenderer::new);
        event.registerEntityRenderer(WolfBossMod.TAION.get(), TaionRenderer::new);
        event.registerEntityRenderer(WolfBossMod.TAION_MINION.get(), TaionMinionRenderer::new);
        event.registerEntityRenderer(WolfBossMod.YOKAI_DANMAKU.get(), YokaiDanmakuRenderer::new);
        event.registerEntityRenderer(WolfBossMod.YOKAI_FIREBALL.get(), YokaiFireballRenderer::new);
        event.registerEntityRenderer(WolfBossMod.BEAR_KING.get(), BearKingRenderer::new);
        event.registerEntityRenderer(WolfBossMod.BEAR_KING_POLAR_BEAR.get(), PolarBearRenderer::new);
        event.registerEntityRenderer(WolfBossMod.ERIMAKI_DRAGON.get(), ErimakiDragonRenderer::new);
        event.registerEntityRenderer(WolfBossMod.HELL_BLAZE.get(), BlazeRenderer::new);
        event.registerEntityRenderer(WolfBossMod.HELL_FIREBALL.get(), HellFireballRenderer::new);
    }
}

package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.BearKingEntity;
import com.wolfboss.entity.ErimakiDragonEntity;
import com.wolfboss.entity.BoarKingEntity;
import com.wolfboss.entity.DeerKingEntity;
import com.wolfboss.entity.GravehoundEntity;
import com.wolfboss.entity.TaionEntity;
import com.wolfboss.entity.WolfBossEntity;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = WolfBossMod.MODID, value = Dist.CLIENT)
public class ClientShakeHandler {
    private static float shakeIntensity = 0.0F;
    private static int shakeTicks = 0;
    private static WolfBossMusicInstance activeMusic = null;

    public static void trigger(float intensity, int durationTicks) {
        shakeIntensity = Math.max(shakeIntensity, intensity);
        shakeTicks = Math.max(shakeTicks, durationTicks);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (shakeTicks > 0) {
            shakeTicks--;
            shakeIntensity *= 0.90F;
            if (shakeTicks == 0) shakeIntensity = 0.0F;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            activeMusic = null;
            return;
        }

        // Violent Spin (猛回転): rapidly rotate the player's facing yaw every tick!
        if (!mc.isPaused() && mc.player.isAlive() && mc.player.hasEffect(WolfBossMod.VIOLENT_SPIN.get())) {
            mc.player.setYRot(mc.player.getYRot() + 28.0F);
        }

        if (activeMusic != null && !mc.getSoundManager().isActive(activeMusic)) {
            activeMusic = null;
        }
        if (activeMusic == null && mc.player.tickCount % 20 == 0) {
            List<ErimakiDragonEntity> dragons = mc.level.getEntitiesOfClass(
                    ErimakiDragonEntity.class, mc.player.getBoundingBox().inflate(84.0D), ErimakiDragonEntity::isAlive);
            if (!dragons.isEmpty()) {
                activeMusic = new WolfBossMusicInstance(dragons.get(0), WolfBossMod.ERIMAKI_DRAGON_BGM.get());
                mc.getSoundManager().play(activeMusic);
                return;
            }
            List<BearKingEntity> bears = mc.level.getEntitiesOfClass(
                    BearKingEntity.class, mc.player.getBoundingBox().inflate(72.0D), BearKingEntity::isAlive);
            if (!bears.isEmpty()) {
                activeMusic = new WolfBossMusicInstance(bears.get(0), WolfBossMod.BEAR_KING_BGM.get());
                mc.getSoundManager().play(activeMusic);
                return;
            }
            List<TaionEntity> taions = mc.level.getEntitiesOfClass(
                    TaionEntity.class, mc.player.getBoundingBox().inflate(64.0D), TaionEntity::isAlive);
            if (!taions.isEmpty()) {
                activeMusic = new WolfBossMusicInstance(taions.get(0), WolfBossMod.TAION_BGM.get());
                mc.getSoundManager().play(activeMusic);
                return;
            }
            List<GravehoundEntity> hounds = mc.level.getEntitiesOfClass(
                    GravehoundEntity.class, mc.player.getBoundingBox().inflate(64.0D), GravehoundEntity::isAlive);
            if (!hounds.isEmpty()) {
                activeMusic = new WolfBossMusicInstance(hounds.get(0), WolfBossMod.GRAVEHOUND_BGM.get());
                mc.getSoundManager().play(activeMusic);
                return;
            }
            List<BoarKingEntity> boars = mc.level.getEntitiesOfClass(
                    BoarKingEntity.class, mc.player.getBoundingBox().inflate(52.0D), BoarKingEntity::isAlive);
            if (!boars.isEmpty()) {
                activeMusic = new WolfBossMusicInstance(boars.get(0), WolfBossMod.BOAR_BGM.get());
                mc.getSoundManager().play(activeMusic);
                return;
            }
            List<DeerKingEntity> deers = mc.level.getEntitiesOfClass(
                    DeerKingEntity.class, mc.player.getBoundingBox().inflate(52.0D), DeerKingEntity::isAlive);
            if (!deers.isEmpty()) {
                activeMusic = new WolfBossMusicInstance(deers.get(0), WolfBossMod.SANCTUARY_BGM.get());
                mc.getSoundManager().play(activeMusic);
                return;
            }
            List<WolfBossEntity> wolves = mc.level.getEntitiesOfClass(
                    WolfBossEntity.class, mc.player.getBoundingBox().inflate(48.0D), WolfBossEntity::isAlive);
            if (!wolves.isEmpty()) {
                activeMusic = new WolfBossMusicInstance(wolves.get(0), WolfBossMod.BOSS_BGM.get());
                mc.getSoundManager().play(activeMusic);
            }
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeTicks > 0 && shakeIntensity > 0.01F) {
            double t = System.nanoTime() * 1.0e-7;
            event.setYaw(event.getYaw() + (float) (Math.sin(t * 2.1) * shakeIntensity));
            event.setPitch(event.getPitch() + (float) (Math.cos(t * 2.7) * shakeIntensity * 0.8));
            event.setRoll(event.getRoll() + (float) (Math.sin(t * 3.3) * shakeIntensity * 0.6));
        }
    }
}

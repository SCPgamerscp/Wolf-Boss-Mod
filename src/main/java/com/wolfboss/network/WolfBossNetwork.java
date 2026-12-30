package com.wolfboss.network;

import com.wolfboss.WolfBossMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class WolfBossNetwork {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(WolfBossMod.MODID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int packetId = 0;

    public static void register() {
        CHANNEL.registerMessage(
                packetId++,
                CameraShakePacket.class,
                CameraShakePacket::encode,
                CameraShakePacket::decode,
                CameraShakePacket::handle
        );
    }

    public static void sendShakeNearby(ServerLevel level, Vec3 center, double range, float intensity, int ticks) {
        double r2 = range * range;
        for (ServerPlayer player : level.players()) {
            double d2 = player.position().distanceToSqr(center);
            if (d2 <= r2) {
                float falloff = (float) Math.max(0.25D, 1.0D - Math.sqrt(d2) / range);
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new CameraShakePacket(intensity * falloff, ticks));
            }
        }
    }
}

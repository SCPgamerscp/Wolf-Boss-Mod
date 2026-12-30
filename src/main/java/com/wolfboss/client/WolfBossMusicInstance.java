package com.wolfboss.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

public class WolfBossMusicInstance extends AbstractTickableSoundInstance {
    private final LivingEntity boss;

    public WolfBossMusicInstance(LivingEntity boss, SoundEvent soundEvent) {
        super(soundEvent, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
        this.boss = boss;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.05F;
        this.relative = true;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || boss.isRemoved() || !boss.isAlive() || mc.player.distanceToSqr(boss) > 60.0D * 60.0D) {
            this.volume -= 0.04F;
            if (this.volume <= 0.01F) {
                this.stop();
            }
            return;
        }
        if (this.volume < 0.75F) {
            this.volume = Math.min(0.75F, this.volume + 0.03F);
        }
    }
}

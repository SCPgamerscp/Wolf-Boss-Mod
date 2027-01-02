package com.wolfboss.event;

import com.wolfboss.WolfBossMod;
import com.wolfboss.advancement.BossAdvancementHelper;
import com.wolfboss.entity.BoarKingEntity;
import com.wolfboss.entity.ErimakiDragonEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

@Mod.EventBusSubscriber(modid = WolfBossMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class BossEventHandlers {
    private static final UUID THREE_KINGS_HP_UUID = UUID.fromString("d7c8e910-4b2a-4c3d-9e5f-1a2b3c4d5e6f");

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !entity.isAlive()) return;

        // 1. Stun enforcement (freeze movement & AI + golden star particles)
        if (entity.hasEffect(WolfBossMod.STUN.get())) {
            Vec3 dm = entity.getDeltaMovement();
            entity.setDeltaMovement(0.0D, Math.min(0.0D, dm.y), 0.0D);
            entity.hurtMarked = true;
            if (entity instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.setDeltaMovement(0.0D, Math.min(0.0D, dm.y), 0.0D);
            }
            if (entity.tickCount % 4 == 0 && entity.level() instanceof ServerLevel sl) {
                double a = (entity.tickCount * 0.45D);
                double r = Math.max(0.55D, entity.getBbWidth() * 0.45D);
                sl.sendParticles(ParticleTypes.CRIT,
                        entity.getX() + Math.cos(a) * r,
                        entity.getY() + entity.getBbHeight() + 0.25D,
                        entity.getZ() + Math.sin(a) * r,
                        2, 0.1D, 0.05D, 0.1D, 0.01D);
                sl.sendParticles(ParticleTypes.END_ROD,
                        entity.getX() - Math.cos(a) * r,
                        entity.getY() + entity.getBbHeight() + 0.3D,
                        entity.getZ() - Math.sin(a) * r,
                        1, 0.05D, 0.05D, 0.05D, 0.0D);
            }
        }

        // 2. Violent Spin (猛回転) enforcement on non-player mobs (players spin smoothly on client!)
        if (entity.hasEffect(WolfBossMod.VIOLENT_SPIN.get())) {
            if (!(entity instanceof Player)) {
                float newYaw = (entity.getYRot() + 34.0F) % 360.0F;
                entity.setYRot(newYaw);
                entity.setYHeadRot(newYaw);
                entity.yBodyRot = newYaw;
                // Slight disorienting lateral drift for mobs
                double a = Math.toRadians(newYaw);
                Vec3 dm = entity.getDeltaMovement();
                entity.setDeltaMovement(dm.x * 0.4D + Math.cos(a) * 0.12D, dm.y, dm.z * 0.4D + Math.sin(a) * 0.12D);
            }
            if (entity.tickCount % 3 == 0 && entity.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK,
                        entity.getX(), entity.getY() + entity.getBbHeight() * 0.6D, entity.getZ(),
                        1, 0.3D, 0.2D, 0.3D, 0.0D);
            }
        }

        // 3. Player armor passives + 3-Boss 4-Piece Ultimate Set Bonus
        if (entity instanceof Player player) {
            boolean hasCrown = player.getItemBySlot(EquipmentSlot.HEAD).is(WolfBossMod.SANCTUARY_CROWN.get());
            boolean hasCloak = player.getItemBySlot(EquipmentSlot.CHEST).is(WolfBossMod.WOLF_KING_CLOAK.get());
            boolean hasLeggings = player.getItemBySlot(EquipmentSlot.LEGS).is(WolfBossMod.STORMFANG_LEGGINGS.get());
            boolean hasBoots = player.getItemBySlot(EquipmentSlot.FEET).is(WolfBossMod.STORMFANG_BOOTS.get());

            if (hasLeggings) {
                refreshBuff(player, MobEffects.DAMAGE_BOOST, 0); // Strength I
            }
            if (hasBoots) {
                refreshBuff(player, MobEffects.MOVEMENT_SPEED, 0); // Speed I
                player.resetFallDistance();
            }

            boolean fullSet = hasCrown && hasCloak && hasLeggings && hasBoots;
            AttributeInstance maxHp = player.getAttribute(Attributes.MAX_HEALTH);
            if (maxHp != null) {
                AttributeModifier existing = maxHp.getModifier(THREE_KINGS_HP_UUID);
                if (fullSet && existing == null) {
                    maxHp.addTransientModifier(new AttributeModifier(
                            THREE_KINGS_HP_UUID, "Three Kings Set Bonus", 20.0D, AttributeModifier.Operation.ADDITION));
                } else if (!fullSet && existing != null) {
                    maxHp.removeModifier(THREE_KINGS_HP_UUID);
                    if (player.getHealth() > player.getMaxHealth()) {
                        player.setHealth(player.getMaxHealth());
                    }
                }
            }
            if (fullSet) {
                refreshBuff(player, MobEffects.DAMAGE_RESISTANCE, 2);
                refreshBuff(player, MobEffects.REGENERATION, 2);
                BossAdvancementHelper.grant(player, "three_kings_full_set");
            }
        }
    }

    private static void refreshBuff(LivingEntity entity, net.minecraft.world.effect.MobEffect effect, int amplifier) {
        MobEffectInstance cur = entity.getEffect(effect);
        if (cur == null || cur.getDuration() < 100 || cur.getAmplifier() < amplifier) {
            entity.addEffect(new MobEffectInstance(effect, 260, amplifier, true, false, true));
        }
    }

    @SubscribeEvent
    public static void onPlayerAttack(AttackEntityEvent event) {
        if (event.getEntity().hasEffect(WolfBossMod.STUN.get())) {
            event.setCanceled(true);
            return;
        }
        if (!event.getEntity().level().isClientSide
                && event.getEntity() instanceof ServerPlayer sp
                && BossAdvancementHelper.isWolfBoss(event.getTarget())) {
            event.getTarget().getPersistentData().putUUID("wolfboss_last_attacker", sp.getUUID());
            event.getTarget().getPersistentData().putLong("wolfboss_last_attack_tick", sp.level().getGameTime());
        }
    }

    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker.hasEffect(WolfBossMod.STUN.get())) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() instanceof Player player) {
            if (event.getSource().is(DamageTypes.LIGHTNING_BOLT)
                    && player.getItemBySlot(EquipmentSlot.LEGS).is(WolfBossMod.STORMFANG_LEGGINGS.get())) {
                event.setCanceled(true);
            } else if (event.getSource().is(DamageTypes.FALL)
                    && player.getItemBySlot(EquipmentSlot.FEET).is(WolfBossMod.STORMFANG_BOOTS.get())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        float amount = event.getAmount();

        // Track boss hit count and pre-hit HP for one-shot advancement detection
        if (!victim.level().isClientSide && BossAdvancementHelper.isWolfBoss(victim) && amount > 0.0F) {
            var pd = victim.getPersistentData();
            pd.putInt("wolfboss_hit_count", pd.getInt("wolfboss_hit_count") + 1);
            pd.putFloat("wolfboss_hp_before_hit", victim.getHealth());
            if (event.getSource().getEntity() instanceof ServerPlayer sp) {
                pd.putUUID("wolfboss_last_attacker", sp.getUUID());
                pd.putLong("wolfboss_last_attack_tick", sp.level().getGameTime());
            }
        }

        // 1. Underworld Blessing (冥府の加護) 3x + Bear King Blessing (森の豊王の加護) 4x outgoing damage (multiplicative!)
        if (event.getSource().getEntity() instanceof LivingEntity attacker) {
            if (attacker.hasEffect(WolfBossMod.UNDERWORLD_BLESSING.get())) {
                amount *= 3.0F;
            }
            if (attacker.hasEffect(WolfBossMod.BEAR_KING_BLESSING.get())) {
                amount *= 4.0F;
            }
            if (attacker.hasEffect(WolfBossMod.HELL_DRAGON_BLESSING.get())) {
                amount *= 10.0F;
            }
        }

        // 1b. Hellfire Mark (業火の呪印): Fire damage x (50 * level)!
        if ((event.getSource().is(DamageTypes.IN_FIRE) || event.getSource().is(DamageTypes.ON_FIRE)
                || event.getSource().is(DamageTypes.LAVA) || event.getSource().is(DamageTypes.HOT_FLOOR))
                && victim.hasEffect(WolfBossMod.HELLFIRE_MARK.get())) {
            MobEffectInstance hm = victim.getEffect(WolfBossMod.HELLFIRE_MARK.get());
            if (hm != null) {
                amount *= (50.0F * (hm.getAmplifier() + 1));
            }
        }

        // 1c. Fall Curse (墜落の呪い): Fall damage x30!
        if (event.getSource().is(DamageTypes.FALL) && victim.hasEffect(WolfBossMod.FALL_CURSE.get())) {
            amount *= 30.0F;
        }

        // 2. Wither Rot (衰弱の腐敗): Wither damage x5!
        if (event.getSource().is(DamageTypes.WITHER)
                && victim.hasEffect(WolfBossMod.WITHER_ROT.get())) {
            amount *= 5.0F;
        }

        // 3. BoarKing parry-stunned: 1.75x damage taken
        if (victim instanceof BoarKingEntity boar && boar.isParryStunned()) {
            amount *= 1.75F;
        }

        // 4. Underworld Blessing (冥府の加護) victim: 90% damage reduction!
        if (victim.hasEffect(WolfBossMod.UNDERWORLD_BLESSING.get())
                && !event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)
                && !event.getSource().is(DamageTypes.GENERIC_KILL)) {
            amount *= 0.10F;
        }

        // 5. Yokai Blessing (大妖怪の加護) victim: 99% damage reduction!
        if (victim.hasEffect(WolfBossMod.YOKAI_BLESSING.get())
                && !event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)
                && !event.getSource().is(DamageTypes.GENERIC_KILL)) {
            amount *= 0.01F;
        }

        // 6. Bear King Blessing (森の豊王の加護) victim: 99.5% damage reduction
        if (victim.hasEffect(WolfBossMod.BEAR_KING_BLESSING.get())
                && !event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)
                && !event.getSource().is(DamageTypes.GENERIC_KILL)) {
            amount *= 0.005F;
        }

        // 7. Hell Dragon Blessing (地獄森の王の加護) victim: 99.99% damage reduction (stacks multiplicatively!)
        if (victim.hasEffect(WolfBossMod.HELL_DRAGON_BLESSING.get())
                && !event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)
                && !event.getSource().is(DamageTypes.GENERIC_KILL)) {
            amount *= 0.0001F;
        }

        event.setAmount(amount);
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity boss = event.getEntity();
        if (boss.level().isClientSide || !BossAdvancementHelper.isWolfBoss(boss)) return;

        DamageSource source = event.getSource();
        ServerPlayer killer = null;
        if (source.getEntity() instanceof ServerPlayer sp) {
            killer = sp;
        } else if (boss.getKillCredit() instanceof ServerPlayer sp) {
            killer = sp;
        } else if (boss.getLastHurtByMob() instanceof ServerPlayer sp) {
            killer = sp;
        } else if (boss.level() instanceof ServerLevel sl) {
            var pd = boss.getPersistentData();
            if (pd.hasUUID("wolfboss_last_attacker")
                    && (sl.getGameTime() - pd.getLong("wolfboss_last_attack_tick")) <= 10L) {
                Player p = sl.getPlayerByUUID(pd.getUUID("wolfboss_last_attacker"));
                if (p instanceof ServerPlayer sp) {
                    killer = sp;
                }
            }
        }

        if (killer != null) {
            // No-armor boss kill challenge
            if (killer.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                    && killer.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                    && killer.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                    && killer.getItemBySlot(EquipmentSlot.FEET).isEmpty()) {
                BossAdvancementHelper.grant(killer, "no_armor_boss_kill");
            }
            // Barehand melee finish challenge
            if (killer.getMainHandItem().isEmpty() && source.getDirectEntity() == killer) {
                BossAdvancementHelper.grant(killer, "barehand_boss_kill");
            }
            // Defeat Erimaki Dragon while cursed with Hellfire Mark
            if (boss instanceof ErimakiDragonEntity && killer.hasEffect(WolfBossMod.HELLFIRE_MARK.get())) {
                BossAdvancementHelper.grant(killer, "hellfire_slayer");
            }
        }

        // One-shot / instant-kill meme advancement: "キルコマンド? まな板? Avaritia?"
        var pd = boss.getPersistentData();
        int hitCount = pd.getInt("wolfboss_hit_count");
        float hpBefore = pd.contains("wolfboss_hp_before_hit")
                ? pd.getFloat("wolfboss_hp_before_hit")
                : boss.getMaxHealth();
        boolean isKillCommand = source.is(DamageTypes.GENERIC_KILL);
        boolean isOneShot = isKillCommand || hitCount <= 1 || hpBefore >= boss.getMaxHealth() * 0.90F;

        if (isOneShot) {
            if (killer != null) {
                BossAdvancementHelper.grant(killer, "one_shot_boss");
            } else if (isKillCommand && boss.level() instanceof ServerLevel sl) {
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(boss) <= 64.0D * 64.0D) {
                        BossAdvancementHelper.grant(sp, "one_shot_boss");
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        // Yokai Blessing (3x) + Bear King Blessing (4x) healing received (multiplicative!)
        float mult = 1.0F;
        if (event.getEntity().hasEffect(WolfBossMod.YOKAI_BLESSING.get())) {
            mult *= 3.0F;
        }
        if (event.getEntity().hasEffect(WolfBossMod.BEAR_KING_BLESSING.get())) {
            mult *= 4.0F;
        }
        if (event.getEntity().hasEffect(WolfBossMod.HELL_DRAGON_BLESSING.get())) {
            mult *= 10.0F;
        }
        if (mult != 1.0F) {
            event.setAmount(event.getAmount() * mult);
        }
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        // Vanilla Wolf 100% drops 1 オオカミの毛皮 (wolf_pelt)
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide && entity.getType() == EntityType.WOLF) {
            event.getDrops().add(new ItemEntity(
                    entity.level(), entity.getX(), entity.getY() + 0.3D, entity.getZ(),
                    new ItemStack(WolfBossMod.WOLF_PELT.get(), 1)));
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        // Harvesting mature Wheat (age >= 7) drops 1-2 Rice (米)
        if (event.getLevel() instanceof Level level && !level.isClientSide) {
            if (event.getState().is(Blocks.WHEAT)
                    && event.getState().hasProperty(CropBlock.AGE)
                    && event.getState().getValue(CropBlock.AGE) >= 7) {
                if (event.getPlayer() == null || !event.getPlayer().isCreative()) {
                    int count = 1 + level.random.nextInt(2);
                    Block.popResource(level, event.getPos(), new ItemStack(WolfBossMod.RICE.get(), count));
                }
            }
        }
    }
}

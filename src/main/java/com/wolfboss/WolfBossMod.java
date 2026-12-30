package com.wolfboss;

import com.wolfboss.block.WolfAltarBlock;
import com.wolfboss.effect.BleedingEffect;
import com.wolfboss.effect.FleshDecayEffect;
import com.wolfboss.effect.ForestBindEffect;
import com.wolfboss.effect.MistVeilEffect;
import com.wolfboss.effect.StunEffect;
import com.wolfboss.effect.UnderworldBlessingEffect;
import com.wolfboss.effect.ViolentSpinEffect;
import com.wolfboss.effect.WitherRotEffect;
import com.wolfboss.effect.WolfDreadEffect;
import com.wolfboss.effect.YokaiBlessingEffect;
import com.wolfboss.effect.BearKingBlessingEffect;
import com.wolfboss.effect.FallCurseEffect;
import com.wolfboss.effect.HellDragonBlessingEffect;
import com.wolfboss.effect.HellfireMarkEffect;
import com.wolfboss.effect.LethalBleedingEffect;
import com.wolfboss.effect.YokaiPoisonEffect;
import com.wolfboss.entity.BearKingEntity;
import com.wolfboss.entity.ErimakiDragonEntity;
import com.wolfboss.entity.HellBlazeEntity;
import com.wolfboss.entity.HellFireballEntity;
import com.wolfboss.entity.BearKingPolarBearEntity;
import com.wolfboss.entity.BoarKingEntity;
import com.wolfboss.entity.DeerKingEntity;
import com.wolfboss.entity.DeerMinionEntity;
import com.wolfboss.entity.GravehoundEntity;
import com.wolfboss.entity.GravehoundWitherSkeletonEntity;
import com.wolfboss.entity.GuardHoglinEntity;
import com.wolfboss.entity.HolyOrbEntity;
import com.wolfboss.entity.PackWolfEntity;
import com.wolfboss.entity.SoulBoltEntity;
import com.wolfboss.entity.SoulChainEntity;
import com.wolfboss.entity.StormBoulderEntity;
import com.wolfboss.entity.WolfBossEntity;
import com.wolfboss.entity.TaionEntity;
import com.wolfboss.entity.TaionMinionEntity;
import com.wolfboss.entity.WolfShockwaveEntity;
import com.wolfboss.entity.YokaiDanmakuEntity;
import com.wolfboss.entity.YokaiFireballEntity;
import com.wolfboss.item.GyudonItem;
import com.wolfboss.item.SanctuaryCrownItem;
import com.wolfboss.item.SanctuarySaplingItem;
import com.wolfboss.item.SanctuaryStaffItem;
import com.wolfboss.item.StormfangBootsItem;
import com.wolfboss.item.StormfangHammerItem;
import com.wolfboss.item.StormfangLeggingsItem;
import com.wolfboss.item.StormfangOfferingItem;
import com.wolfboss.item.TacticalElixirItem;
import com.wolfboss.item.UnderworldElixirItem;
import com.wolfboss.item.UnderworldOfferingItem;
import com.wolfboss.item.WolfKingCloakItem;
import com.wolfboss.item.WolfKingGreatswordItem;
import com.wolfboss.item.TaionSealItem;
import com.wolfboss.item.WolfKingHornItem;
import com.wolfboss.item.BearKingCakeItem;
import com.wolfboss.item.DespairStarItem;
import com.wolfboss.item.HellDragonCookieItem;
import com.wolfboss.item.BearKingOfferingItem;
import com.wolfboss.item.YokaiElixirItem;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.GeckoLib;

@Mod(WolfBossMod.MODID)
public class WolfBossMod {
    public static final String MODID = "wolfboss";

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MODID);
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // ==================== ENTITIES ====================
    public static final RegistryObject<EntityType<WolfBossEntity>> WOLF_BOSS =
            ENTITY_TYPES.register("wolf_boss",
                    () -> EntityType.Builder.of(WolfBossEntity::new, MobCategory.MONSTER)
                            .sized(2.8F, 2.9F).fireImmune().clientTrackingRange(12)
                            .build(new ResourceLocation(MODID, "wolf_boss").toString()));

    public static final RegistryObject<EntityType<PackWolfEntity>> PACK_WOLF =
            ENTITY_TYPES.register("pack_wolf",
                    () -> EntityType.Builder.of(PackWolfEntity::new, MobCategory.MONSTER)
                            .sized(0.85F, 1.05F).clientTrackingRange(10)
                            .build(new ResourceLocation(MODID, "pack_wolf").toString()));

    public static final RegistryObject<EntityType<WolfShockwaveEntity>> WOLF_SHOCKWAVE =
            ENTITY_TYPES.register("wolf_shockwave",
                    () -> EntityType.Builder.<WolfShockwaveEntity>of(WolfShockwaveEntity::new, MobCategory.MISC)
                            .sized(1.6F, 0.9F).clientTrackingRange(8).updateInterval(2)
                            .build(new ResourceLocation(MODID, "wolf_shockwave").toString()));

    public static final RegistryObject<EntityType<DeerKingEntity>> DEER_KING =
            ENTITY_TYPES.register("deer_king",
                    () -> EntityType.Builder.of(DeerKingEntity::new, MobCategory.MONSTER)
                            .sized(2.8F, 3.8F).fireImmune().clientTrackingRange(14)
                            .build(new ResourceLocation(MODID, "deer_king").toString()));

    public static final RegistryObject<EntityType<DeerMinionEntity>> DEER_MINION =
            ENTITY_TYPES.register("deer_minion",
                    () -> EntityType.Builder.of(DeerMinionEntity::new, MobCategory.MONSTER)
                            .sized(1.15F, 1.65F).clientTrackingRange(10)
                            .build(new ResourceLocation(MODID, "deer_minion").toString()));

    public static final RegistryObject<EntityType<HolyOrbEntity>> HOLY_ORB =
            ENTITY_TYPES.register("holy_orb",
                    () -> EntityType.Builder.<HolyOrbEntity>of(HolyOrbEntity::new, MobCategory.MISC)
                            .sized(0.9F, 0.9F).clientTrackingRange(10).updateInterval(2)
                            .build(new ResourceLocation(MODID, "holy_orb").toString()));

    public static final RegistryObject<EntityType<BoarKingEntity>> BOAR_KING =
            ENTITY_TYPES.register("boar_king",
                    () -> EntityType.Builder.of(BoarKingEntity::new, MobCategory.MONSTER)
                            .sized(3.2F, 3.0F).fireImmune().clientTrackingRange(14)
                            .build(new ResourceLocation(MODID, "boar_king").toString()));

    public static final RegistryObject<EntityType<GuardHoglinEntity>> GUARD_HOGLIN =
            ENTITY_TYPES.register("guard_hoglin",
                    () -> EntityType.Builder.of(GuardHoglinEntity::new, MobCategory.MONSTER)
                            .sized(1.3964844F, 1.4F).clientTrackingRange(10)
                            .build(new ResourceLocation(MODID, "guard_hoglin").toString()));

    public static final RegistryObject<EntityType<StormBoulderEntity>> STORM_BOULDER =
            ENTITY_TYPES.register("storm_boulder",
                    () -> EntityType.Builder.<StormBoulderEntity>of(StormBoulderEntity::new, MobCategory.MISC)
                            .sized(1.15F, 1.15F).clientTrackingRange(10).updateInterval(2)
                            .build(new ResourceLocation(MODID, "storm_boulder").toString()));

    public static final RegistryObject<EntityType<GravehoundEntity>> GRAVEHOUND =
            ENTITY_TYPES.register("gravehound",
                    () -> EntityType.Builder.of(GravehoundEntity::new, MobCategory.MONSTER)
                            .sized(3.4F, 3.6F).fireImmune().clientTrackingRange(16)
                            .build(new ResourceLocation(MODID, "gravehound").toString()));

    public static final RegistryObject<EntityType<GravehoundWitherSkeletonEntity>> GRAVEHOUND_WITHER_SKELETON =
            ENTITY_TYPES.register("gravehound_wither_skeleton",
                    () -> EntityType.Builder.of(GravehoundWitherSkeletonEntity::new, MobCategory.MONSTER)
                            .sized(0.7F, 2.4F).fireImmune().clientTrackingRange(10)
                            .build(new ResourceLocation(MODID, "gravehound_wither_skeleton").toString()));

    public static final RegistryObject<EntityType<SoulChainEntity>> SOUL_CHAIN =
            ENTITY_TYPES.register("soul_chain",
                    () -> EntityType.Builder.of(SoulChainEntity::new, MobCategory.MISC)
                            .sized(0.9F, 2.4F).fireImmune().clientTrackingRange(10)
                            .build(new ResourceLocation(MODID, "soul_chain").toString()));

    public static final RegistryObject<EntityType<SoulBoltEntity>> SOUL_BOLT =
            ENTITY_TYPES.register("soul_bolt",
                    () -> EntityType.Builder.<SoulBoltEntity>of(SoulBoltEntity::new, MobCategory.MISC)
                            .sized(0.8F, 0.8F).clientTrackingRange(10).updateInterval(2)
                            .build(new ResourceLocation(MODID, "soul_bolt").toString()));

    public static final RegistryObject<EntityType<TaionEntity>> TAION =
            ENTITY_TYPES.register("taion",
                    () -> EntityType.Builder.of(TaionEntity::new, MobCategory.MONSTER)
                            .sized(3.2F, 3.4F).fireImmune().clientTrackingRange(16)
                            .build(new ResourceLocation(MODID, "taion").toString()));

    public static final RegistryObject<EntityType<TaionMinionEntity>> TAION_MINION =
            ENTITY_TYPES.register("taion_minion",
                    () -> EntityType.Builder.of(TaionMinionEntity::new, MobCategory.MONSTER)
                            .sized(1.6F, 1.8F).fireImmune().clientTrackingRange(12)
                            .build(new ResourceLocation(MODID, "taion_minion").toString()));

    public static final RegistryObject<EntityType<YokaiDanmakuEntity>> YOKAI_DANMAKU =
            ENTITY_TYPES.register("yokai_danmaku",
                    () -> EntityType.Builder.<YokaiDanmakuEntity>of(YokaiDanmakuEntity::new, MobCategory.MISC)
                            .sized(0.55F, 0.55F).clientTrackingRange(12).updateInterval(2)
                            .build(new ResourceLocation(MODID, "yokai_danmaku").toString()));

    public static final RegistryObject<EntityType<YokaiFireballEntity>> YOKAI_FIREBALL =
            ENTITY_TYPES.register("yokai_fireball",
                    () -> EntityType.Builder.<YokaiFireballEntity>of(YokaiFireballEntity::new, MobCategory.MISC)
                            .sized(1.1F, 1.1F).clientTrackingRange(16).updateInterval(2)
                            .build(new ResourceLocation(MODID, "yokai_fireball").toString()));

    public static final RegistryObject<EntityType<BearKingEntity>> BEAR_KING =
            ENTITY_TYPES.register("bear_king",
                    () -> EntityType.Builder.of(BearKingEntity::new, MobCategory.MONSTER)
                            .sized(5.2F, 6.8F).fireImmune().clientTrackingRange(18)
                            .build(new ResourceLocation(MODID, "bear_king").toString()));

    public static final RegistryObject<EntityType<BearKingPolarBearEntity>> BEAR_KING_POLAR_BEAR =
            ENTITY_TYPES.register("bear_king_polar_bear",
                    () -> EntityType.Builder.of(BearKingPolarBearEntity::new, MobCategory.MONSTER)
                            .sized(1.4F, 1.4F).clientTrackingRange(12)
                            .build(new ResourceLocation(MODID, "bear_king_polar_bear").toString()));

    public static final RegistryObject<EntityType<ErimakiDragonEntity>> ERIMAKI_DRAGON =
            ENTITY_TYPES.register("erimaki_dragon",
                    () -> EntityType.Builder.of(ErimakiDragonEntity::new, MobCategory.MONSTER)
                            .sized(5.6F, 6.4F).fireImmune().clientTrackingRange(20)
                            .build(new ResourceLocation(MODID, "erimaki_dragon").toString()));

    public static final RegistryObject<EntityType<HellBlazeEntity>> HELL_BLAZE =
            ENTITY_TYPES.register("hell_blaze",
                    () -> EntityType.Builder.of(HellBlazeEntity::new, MobCategory.MONSTER)
                            .sized(0.6F, 1.8F).fireImmune().clientTrackingRange(14)
                            .build(new ResourceLocation(MODID, "hell_blaze").toString()));

    public static final RegistryObject<EntityType<HellFireballEntity>> HELL_FIREBALL =
            ENTITY_TYPES.register("hell_fireball",
                    () -> EntityType.Builder.<HellFireballEntity>of(HellFireballEntity::new, MobCategory.MISC)
                            .sized(1.2F, 1.2F).clientTrackingRange(16).updateInterval(2)
                            .build(new ResourceLocation(MODID, "hell_fireball").toString()));

    // ==================== BLOCKS ====================
    public static final RegistryObject<Block> WOLF_ALTAR =
            BLOCKS.register("wolf_altar",
                    () -> new WolfAltarBlock(BlockBehaviour.Properties.of()
                            .mapColor(MapColor.STONE).strength(5.0F, 1200.0F)
                            .sound(SoundType.STONE).lightLevel(state -> 10).requiresCorrectToolForDrops()));

    // ==================== ITEMS ====================
    public static final RegistryObject<Item> WOLF_ALTAR_ITEM =
            ITEMS.register("wolf_altar", () -> new BlockItem(WOLF_ALTAR.get(), new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> WOLF_KING_HORN =
            ITEMS.register("wolf_king_horn", () -> new WolfKingHornItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> WOLF_KING_FANG =
            ITEMS.register("wolf_king_fang", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> WOLF_KING_GREATSWORD =
            ITEMS.register("wolf_king_greatsword", () -> new WolfKingGreatswordItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> WOLF_KING_CLOAK =
            ITEMS.register("wolf_king_cloak", () -> new WolfKingCloakItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> CRIMSON_ELIXIR =
            ITEMS.register("crimson_elixir", () -> new TacticalElixirItem(TacticalElixirItem.Kind.HEAL, new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> MIST_FLASK =
            ITEMS.register("mist_flask", () -> new TacticalElixirItem(TacticalElixirItem.Kind.MIST, new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> STAMINA_TONIC =
            ITEMS.register("stamina_tonic", () -> new TacticalElixirItem(TacticalElixirItem.Kind.STAMINA, new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> WOLF_BOSS_SPAWN_EGG =
            ITEMS.register("wolf_boss_spawn_egg", () -> new ForgeSpawnEggItem(WOLF_BOSS, 0x4B5563, 0xFFB833, new Item.Properties()));
    public static final RegistryObject<Item> PACK_WOLF_SPAWN_EGG =
            ITEMS.register("pack_wolf_spawn_egg", () -> new ForgeSpawnEggItem(PACK_WOLF, 0x2F3742, 0xFF3624, new Item.Properties()));

    // Deer King Items
    public static final RegistryObject<Item> SANCTUARY_SAPLING =
            ITEMS.register("sanctuary_sapling", () -> new SanctuarySaplingItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> DEER_KING_ANTLER =
            ITEMS.register("deer_king_antler", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> SANCTUARY_STAFF =
            ITEMS.register("sanctuary_staff", () -> new SanctuaryStaffItem(new Item.Properties().stacksTo(1).durability(1200).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> SANCTUARY_CROWN =
            ITEMS.register("sanctuary_crown", () -> new SanctuaryCrownItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> DEER_KING_SPAWN_EGG =
            ITEMS.register("deer_king_spawn_egg", () -> new ForgeSpawnEggItem(DEER_KING, 0x5C412D, 0x34F8D2, new Item.Properties()));
    public static final RegistryObject<Item> DEER_MINION_SPAWN_EGG =
            ITEMS.register("deer_minion_spawn_egg", () -> new ForgeSpawnEggItem(DEER_MINION, 0x705038, 0xFFD23F, new Item.Properties()));

    // Boar King Items
    public static final RegistryObject<Item> STORMFANG_OFFERING =
            ITEMS.register("stormfang_offering", () -> new StormfangOfferingItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> STORMFANG_TUSK =
            ITEMS.register("stormfang_tusk", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> STORMFANG_HAMMER =
            ITEMS.register("stormfang_hammer", () -> new StormfangHammerItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> STORMFANG_LEGGINGS =
            ITEMS.register("stormfang_leggings", () -> new StormfangLeggingsItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> STORMFANG_BOOTS =
            ITEMS.register("stormfang_boots", () -> new StormfangBootsItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> BOAR_KING_SPAWN_EGG =
            ITEMS.register("boar_king_spawn_egg", () -> new ForgeSpawnEggItem(BOAR_KING, 0x5E3822, 0x38D9FF, new Item.Properties()));
    public static final RegistryObject<Item> GUARD_HOGLIN_SPAWN_EGG =
            ITEMS.register("guard_hoglin_spawn_egg", () -> new ForgeSpawnEggItem(GUARD_HOGLIN, 0x8A5640, 0x5CE1FF, new Item.Properties()));

    // Gravehound Items
    public static final RegistryObject<Item> WOLF_PELT =
            ITEMS.register("wolf_pelt", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> UNDERWORLD_OFFERING =
            ITEMS.register("underworld_offering", () -> new UnderworldOfferingItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> UNDERWORLD_ELIXIR =
            ITEMS.register("underworld_elixir", () -> new UnderworldElixirItem(new Item.Properties().stacksTo(64).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> GRAVEHOUND_SPAWN_EGG =
            ITEMS.register("gravehound_spawn_egg", () -> new ForgeSpawnEggItem(GRAVEHOUND, 0x242029, 0x35F5DF, new Item.Properties()));
    public static final RegistryObject<Item> RICE =
            ITEMS.register("rice", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GYUDON =
            ITEMS.register("gyudon", () -> new GyudonItem(new Item.Properties().stacksTo(64).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> GRAVEHOUND_WITHER_SKELETON_SPAWN_EGG =
            ITEMS.register("gravehound_wither_skeleton_spawn_egg", () -> new ForgeSpawnEggItem(GRAVEHOUND_WITHER_SKELETON, 0x1A181E, 0x9B4DFF, new Item.Properties()));

    // Taion Items
    public static final RegistryObject<Item> TAION_SEAL =
            ITEMS.register("taion_seal", () -> new TaionSealItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> YOKAI_ELIXIR =
            ITEMS.register("yokai_elixir", () -> new YokaiElixirItem(new Item.Properties().stacksTo(64).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> TAION_SPAWN_EGG =
            ITEMS.register("taion_spawn_egg", () -> new ForgeSpawnEggItem(TAION, 0xD49022, 0xD92828, new Item.Properties()));
    public static final RegistryObject<Item> TAION_MINION_SPAWN_EGG =
            ITEMS.register("taion_minion_spawn_egg", () -> new ForgeSpawnEggItem(TAION_MINION, 0xA86B1A, 0xFFAE33, new Item.Properties()));

    // Bear King Items
    public static final RegistryObject<Item> FOREST_OFFERING =
            ITEMS.register("forest_offering", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> BEAR_KING_OFFERING =
            ITEMS.register("bear_king_offering", () -> new BearKingOfferingItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> BEAR_KING_CAKE =
            ITEMS.register("bear_king_cake", () -> new BearKingCakeItem(new Item.Properties().stacksTo(64).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> BEAR_KING_SPAWN_EGG =
            ITEMS.register("bear_king_spawn_egg", () -> new ForgeSpawnEggItem(BEAR_KING, 0x4E331F, 0x1E9E45, new Item.Properties()));
    public static final RegistryObject<Item> BEAR_KING_POLAR_BEAR_SPAWN_EGG =
            ITEMS.register("bear_king_polar_bear_spawn_egg", () -> new ForgeSpawnEggItem(BEAR_KING_POLAR_BEAR, 0xEAEFF2, 0xD92828, new Item.Properties()));

    // Erimaki Dragon Items
    public static final RegistryObject<Item> DESPAIR_STAR =
            ITEMS.register("despair_star", () -> new DespairStarItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> HELL_DRAGON_COOKIE =
            ITEMS.register("hell_dragon_cookie", () -> new HellDragonCookieItem(new Item.Properties().stacksTo(64).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> ERIMAKI_DRAGON_SPAWN_EGG =
            ITEMS.register("erimaki_dragon_spawn_egg", () -> new ForgeSpawnEggItem(ERIMAKI_DRAGON, 0x5C1D24, 0xFF7B14, new Item.Properties()));
    public static final RegistryObject<Item> HELL_BLAZE_SPAWN_EGG =
            ITEMS.register("hell_blaze_spawn_egg", () -> new ForgeSpawnEggItem(HELL_BLAZE, 0x991B1B, 0xFFCC33, new Item.Properties()));

    // ==================== MOB EFFECTS ====================
    public static final RegistryObject<MobEffect> BLEEDING = MOB_EFFECTS.register("bleeding", BleedingEffect::new);
    public static final RegistryObject<MobEffect> WOLF_DREAD = MOB_EFFECTS.register("wolf_dread", WolfDreadEffect::new);
    public static final RegistryObject<MobEffect> MIST_VEIL = MOB_EFFECTS.register("mist_veil", MistVeilEffect::new);
    public static final RegistryObject<MobEffect> FOREST_BIND = MOB_EFFECTS.register("forest_bind", ForestBindEffect::new);
    public static final RegistryObject<MobEffect> STUN = MOB_EFFECTS.register("stun", StunEffect::new);
    public static final RegistryObject<MobEffect> WITHER_ROT = MOB_EFFECTS.register("wither_rot", WitherRotEffect::new);
    public static final RegistryObject<MobEffect> FLESH_DECAY = MOB_EFFECTS.register("flesh_decay", FleshDecayEffect::new);
    public static final RegistryObject<MobEffect> VIOLENT_SPIN = MOB_EFFECTS.register("violent_spin", ViolentSpinEffect::new);
    public static final RegistryObject<MobEffect> UNDERWORLD_BLESSING = MOB_EFFECTS.register("underworld_blessing", UnderworldBlessingEffect::new);
    public static final RegistryObject<MobEffect> YOKAI_POISON = MOB_EFFECTS.register("yokai_poison", YokaiPoisonEffect::new);
    public static final RegistryObject<MobEffect> YOKAI_BLESSING = MOB_EFFECTS.register("yokai_blessing", YokaiBlessingEffect::new);
    public static final RegistryObject<MobEffect> LETHAL_BLEEDING = MOB_EFFECTS.register("lethal_bleeding", LethalBleedingEffect::new);
    public static final RegistryObject<MobEffect> BEAR_KING_BLESSING = MOB_EFFECTS.register("bear_king_blessing", BearKingBlessingEffect::new);
    public static final RegistryObject<MobEffect> HELLFIRE_MARK = MOB_EFFECTS.register("hellfire_mark", HellfireMarkEffect::new);
    public static final RegistryObject<MobEffect> FALL_CURSE = MOB_EFFECTS.register("fall_curse", FallCurseEffect::new);
    public static final RegistryObject<MobEffect> HELL_DRAGON_BLESSING = MOB_EFFECTS.register("hell_dragon_blessing", HellDragonBlessingEffect::new);

    // ==================== SOUNDS ====================
    private static RegistryObject<SoundEvent> regSound(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, name)));
    }

    public static final RegistryObject<SoundEvent> BOSS_BGM = regSound("music.boss_bgm");
    public static final RegistryObject<SoundEvent> SANCTUARY_BGM = regSound("music.sanctuary_bgm");
    public static final RegistryObject<SoundEvent> BOAR_BGM = regSound("music.boar_bgm");
    public static final RegistryObject<SoundEvent> GRAVEHOUND_BGM = regSound("music.gravehound_bgm");
    public static final RegistryObject<SoundEvent> TAION_BGM = regSound("music.taion_bgm");
    public static final RegistryObject<SoundEvent> BEAR_KING_BGM = regSound("music.bear_king_bgm");
    public static final RegistryObject<SoundEvent> ERIMAKI_DRAGON_BGM = regSound("music.erimaki_dragon_bgm");
    public static final RegistryObject<SoundEvent> BOAR_ROAR = regSound("entity.boar_king.roar");
    public static final RegistryObject<SoundEvent> BOAR_STOMP = regSound("entity.boar_king.stomp");
    public static final RegistryObject<SoundEvent> BOAR_STUN = regSound("entity.boar_king.stun");
    public static final RegistryObject<SoundEvent> ROCK_SMASH = regSound("entity.boar_king.rock_smash");
    public static final RegistryObject<SoundEvent> ROCK_THROW = regSound("entity.boar_king.rock_throw");
    public static final RegistryObject<SoundEvent> PARRY_CLANG = regSound("entity.boar_king.parry_clang");
    public static final RegistryObject<SoundEvent> BOAR_THUNDER = regSound("entity.boar_king.thunder");

    // ==================== CREATIVE TAB ====================
    public static final RegistryObject<CreativeModeTab> MAIN_TAB =
            CREATIVE_TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("creativetab.wolfboss.main"))
                    .icon(() -> new ItemStack(UNDERWORLD_ELIXIR.get()))
                    .displayItems((params, output) -> {
                        output.accept(WOLF_ALTAR_ITEM.get());
                        output.accept(WOLF_KING_HORN.get());
                        output.accept(WOLF_KING_FANG.get());
                        output.accept(WOLF_KING_GREATSWORD.get());
                        output.accept(WOLF_KING_CLOAK.get());
                        output.accept(CRIMSON_ELIXIR.get());
                        output.accept(MIST_FLASK.get());
                        output.accept(STAMINA_TONIC.get());
                        output.accept(WOLF_BOSS_SPAWN_EGG.get());
                        output.accept(PACK_WOLF_SPAWN_EGG.get());
                        output.accept(SANCTUARY_SAPLING.get());
                        output.accept(DEER_KING_ANTLER.get());
                        output.accept(SANCTUARY_STAFF.get());
                        output.accept(SANCTUARY_CROWN.get());
                        output.accept(DEER_KING_SPAWN_EGG.get());
                        output.accept(DEER_MINION_SPAWN_EGG.get());
                        output.accept(STORMFANG_OFFERING.get());
                        output.accept(STORMFANG_TUSK.get());
                        output.accept(STORMFANG_HAMMER.get());
                        output.accept(STORMFANG_LEGGINGS.get());
                        output.accept(STORMFANG_BOOTS.get());
                        output.accept(BOAR_KING_SPAWN_EGG.get());
                        output.accept(GUARD_HOGLIN_SPAWN_EGG.get());
                        output.accept(WOLF_PELT.get());
                        output.accept(UNDERWORLD_OFFERING.get());
                        output.accept(UNDERWORLD_ELIXIR.get());
                        output.accept(RICE.get());
                        output.accept(GYUDON.get());
                        output.accept(GRAVEHOUND_SPAWN_EGG.get());
                        output.accept(GRAVEHOUND_WITHER_SKELETON_SPAWN_EGG.get());
                        output.accept(TAION_SEAL.get());
                        output.accept(YOKAI_ELIXIR.get());
                        output.accept(TAION_SPAWN_EGG.get());
                        output.accept(TAION_MINION_SPAWN_EGG.get());
                        output.accept(FOREST_OFFERING.get());
                        output.accept(BEAR_KING_OFFERING.get());
                        output.accept(BEAR_KING_CAKE.get());
                        output.accept(BEAR_KING_SPAWN_EGG.get());
                        output.accept(BEAR_KING_POLAR_BEAR_SPAWN_EGG.get());
                        output.accept(DESPAIR_STAR.get());
                        output.accept(HELL_DRAGON_COOKIE.get());
                        output.accept(ERIMAKI_DRAGON_SPAWN_EGG.get());
                        output.accept(HELL_BLAZE_SPAWN_EGG.get());
                    })
                    .build());

    public WolfBossMod() {
        GeckoLib.initialize();
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITY_TYPES.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        MOB_EFFECTS.register(modEventBus);
        SOUND_EVENTS.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerAttributes);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(WolfBossNetwork::register);
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(WOLF_BOSS.get(), WolfBossEntity.createAttributes().build());
        event.put(PACK_WOLF.get(), PackWolfEntity.createAttributes().build());
        event.put(DEER_KING.get(), DeerKingEntity.createAttributes().build());
        event.put(DEER_MINION.get(), DeerMinionEntity.createAttributes().build());
        event.put(BOAR_KING.get(), BoarKingEntity.createAttributes().build());
        event.put(GUARD_HOGLIN.get(), GuardHoglinEntity.createGuardAttributes().build());
        event.put(GRAVEHOUND.get(), GravehoundEntity.createAttributes().build());
        event.put(GRAVEHOUND_WITHER_SKELETON.get(), GravehoundWitherSkeletonEntity.createMinionAttributes().build());
        event.put(SOUL_CHAIN.get(), SoulChainEntity.createAttributes().build());
        event.put(TAION.get(), TaionEntity.createAttributes().build());
        event.put(TAION_MINION.get(), TaionMinionEntity.createAttributes().build());
        event.put(BEAR_KING.get(), BearKingEntity.createAttributes().build());
        event.put(BEAR_KING_POLAR_BEAR.get(), BearKingPolarBearEntity.createMinionAttributes().build());
        event.put(ERIMAKI_DRAGON.get(), ErimakiDragonEntity.createAttributes().build());
        event.put(HELL_BLAZE.get(), HellBlazeEntity.createMinionAttributes().build());
    }
}

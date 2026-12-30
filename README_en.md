[日本語](README.md) | **English**

# Okami Juouden — Legend of the Sovereign Beasts (Wolf Boss Mod)

An ultra-challenging multi-boss mod for **Minecraft Forge 1.20.1**.  
Adds **7 custom sovereign beasts, yokai, and a true final boss** powered by **GeckoLib 4**, featuring custom 3D models, multi-phase transformations, dedicated boss BGM, camera shake, custom debuffs, and high-tier elixirs & supreme treats.

- **Minecraft Version**: `1.20.1` (Forge `47.3.0` or higher)
- **Required Dependency**: [GeckoLib 4](https://www.curseforge.com/minecraft/mc-mods/geckolib) (`4.4.9` recommended)
- **Mod ID**: `wolfboss`
- **Current Version**: `8.0.5`

## Key Features

- **7 Escalating Custom Bosses**: Progress from the *King of the Wolf Pack* all the way to the 12-phase final boss, *Erimaki Dragon, King of the Hell Forest*.
- **Zero Griefing & Zero Fire Spread**: Every explosion, lightning strike, fireball, shockwave, and Hell Breath deals **zero terrain destruction and zero fire spread**, keeping survival bases and Mob Battle arenas completely intact.
- **Built for Mob Battles**: Friendly-fire immunity between bosses and their minions, automatic minion target syncing, automatic minion despawn upon boss defeat, continuous target-facing tracking, and full debuff vulnerability across all bosses.
- **Multi-Phase Transformations & Custom BGM**: Dynamic phase glow colors, extended regeneration phases, and dedicated boss battle music tracks for every boss.

## Boss Roster

| # | Boss Name | Summon Item | Phases | Signature Mechanics & Gimmicks | Main Drops & Rewards |
|---|---|---|---|---|---|
| 1 | **King of the Wolf Pack** | Horn of the Wolf King | 2 | Shockwaves, Bleeding debuff, Dire Pack Wolf summons, ancient ruins arena unfolding | Wolf King's Fang (crafts *Fenrir Fang Greatsword* & *Wolf King's Fur Cloak*) |
| 2 | **Sanctuary Deer King** | Sanctuary Sapling | 2 | Holy Sanctuary Orbs, Forest Bind, Sanctuary Stag Aspect summons | Deer King's Antler (crafts *Staff of the Sanctuary* & *Crown of the Sanctuary*) |
| 3 | **Stormfang Rock Boar King** | Stormfang Offering | 2 | Boulder throw (shield-parry for 5s stun), thunder slam, Stormfang Guard Hoglin summons | Stormfang Tusk (crafts *Stormfang Warhammer*, *Legplates* & *Greaves*) |
| 4 | **Gravehound of the Underworld** | Underworld Flesh Offering | 4 | 4-stage regeneration, Wither Rot / Flesh Decay / Violent Spin, Soul Chains & Underworld Wither Guard summons | Underworld Elixir Box (90% DMG reduction & 3x ATK) |
| 5 | **Daiyokai Taion** | Golden Seal of Taion | 5 | Twin-headed yokai flames, Yokai Venom, 5-burst explosions, danmaku orbs & minion summons | Daiyokai Elixir Box (99% DMG reduction & 3x Healing) |
| 6 | **Forest Harvest King** | Golden Offering of the Harvest King | 7 | 7-color aura & long regen phases, Lethal Bleeding on all attacks, grab-and-slam, boulder throw, 5s-telegraphed Rage Slash, Frenzied Bear summons | 5 Shulker Boxes packed with *Supreme Cake of the Forest Harvest King* (99.5% DMG reduction, 4x ATK, 4x Healing) |
| 7 | **Erimaki Dragon, King of the Hell Forest** | Star of Despair | 12 | **Final Boss**. 12-color glow & long regen phases, Hellfire Mark (50x × Lv fire vulnerability), Curse of Plummeting (30x fall DMG) + 20-block sky launch, flying 10-shot Power-20 Fireballs, 3D anti-air chasing *Hell Breath* (1000 fire DMG / 0.5s for 20s; negated by Fire Resistance), 10 rapid-fire Hell Forest Inferno Blazes | 7 Shulker Boxes packed with *Supreme Cookie of the Hell Forest King* (2h of 99.99% DMG reduction, 10x ATK, 10x Healing) |

## Notable Items, Gear & Buffs

- **Summon Items**: Craft each boss's summoning item and right-click to summon immediately (e.g., *Star of Despair* is a shapeless craft of 2 Nether Stars).
- **Three Kings 4-Piece Armor Set**: Wearing *Crown of the Sanctuary*, *Wolf King's Fur Cloak*, *Stormfang Legplates*, and *Stormfang Greaves* together activates a set bonus (Resistance III, +20 Max HP, Regeneration III).
- **Combat Support Meal — Gyudon (Beef Bowl)**: Always edible; grants Resistance III, Regeneration III, and Strength IV for 8 minutes.
- **Multiplicative Stacking**: *Underworld Elixir*, *Daiyokai Elixir*, *Supreme Cake of the Forest Harvest King*, and *Supreme Cookie of the Hell Forest King* stack multiplicatively when used together.

## Installation (Players)

1. Install **Minecraft Forge `47.3.0` or higher** for Minecraft `1.20.1`.
2. Place **GeckoLib 4 (`4.4.9`)** into your `mods` folder.
3. Place `wolfboss-8.0.5.jar` from Releases into your `mods` folder.
4. Launch Minecraft and craft the summoning items (or grab them from the Creative tab).

## Building from Source (Developers)

### Requirements
- **JDK 17**
- **Gradle 8.8** (or a ForgeGradle-compatible Gradle Wrapper)

### Build Steps
```bash
git clone <repository-url>
cd <repository-directory>
gradle build
```
The compiled mod JAR will be output to `build/libs/wolfboss-8.0.5.jar`.

## Project Structure

```text
.
├── build.gradle
├── gradle.properties
├── settings.gradle
├── README.md
├── README_en.md
└── src/main/
    ├── java/com/wolfboss/
    │   ├── WolfBossMod.java        # Entry point & registries
    │   ├── block/                  # Custom blocks (Wolf King Altar, etc.)
    │   ├── client/                 # Renderers, Geo models, camera shake & BGM handler
    │   ├── effect/                 # Custom buffs & debuffs
    │   ├── entity/                 # 7 bosses, minions & projectile entities
    │   ├── event/                  # Damage scaling, set bonuses & event handlers
    │   ├── item/                   # Summon items, weapons, armor, elixirs & supreme treats
    │   └── network/                # Custom packets (camera shake, etc.)
    └── resources/
        ├── META-INF/mods.toml
        ├── assets/wolfboss/        # Geo models, animations, textures, BGM & lang files
        └── data/wolfboss/          # Recipes, advancements & loot tables
```

## License

All Rights Reserved (adjust terms for video usage, modpacks, or redistribution in your repository as desired).

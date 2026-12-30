# White Scythe Core (`white_scythe`)

Core mod for the **White Scythe Magic** Co-op modpack (Minecraft `1.21.1` / NeoForge `21.1.268` / Java `21`), featuring the signature **White Scythe — เคียวพิพากษา (Design #7: Crystalline Air-Forged)**.

## Features (v1.2.1)
1. **3-Tier Awakening Progression (Smithing Table — Preserves 100% of Enchantments):**
   - **Tier I — Dormant (`white_scythe:white_scythe_dormant`):** Starter (`7.0` DMG, `800` durability), Passive Stages 1–2 (`+6 / +9`), Parry (`[V]`) 60% DR + `+1` hit.
   - **Tier II — Awakened (`white_scythe:white_scythe_awakened`):** Mid-Game (`9.5` DMG, `1800` durability), Passive Stages 1–5 (`+8/+12/+16/+20/+24`), **Overcharge Aura** (hits 12–14), Right-Click `White Crescent Slash`, `Shift+Right-Click` `Air-Forged Judgment` with **Recall Burst** (`+20%` DMG per recalled crystal) and temporary **Crystal Pillars** (pure entity, zero block griefing), Parry 100% block + `+3` hits (instant crystal counter detonation!) with **Counter Shockwave**. Upgraded via Smithing Table using `white_scythe:awakening_crystal` + `minecraft:amethyst_shard`.
   - **Tier III — Transcendent (`white_scythe:white_scythe`):** Endgame (`15.0` DMG, `1.5` ATK SPD, `3000` durability), the whole Awakened kit plus:
     - **Orbital Judgment:** the 15-hit finisher leaves 5 crystals circling the wielder for `15s`. Every swing that lands sends one after the target (`8.0` magic). While any remain, damage dealt is `+20%` and damage taken `-20%`.
     - **Judgment Domain:** `Shift+Right-Click` also claims a `10`-block circle for `15s` (cooldown `25s`). Foes inside get Slowness II, take `+15%` damage from every source, and erode each second for `12%` of the wielder's current Attack Damage.
     - Upgraded via Smithing Table using `white_scythe:transcendent_core` + `minecraft:nether_star`.
2. **GeckoLib 4.9.6 Animated Models & Selective Glowmask:**
   - One model per tier: `white_scythe_dormant` (sealed, no glow), `white_scythe_07` (Awakened) and `white_scythe_transcendent` (halo, wing arc, core and fins).
   - Animated bone groups (`idle`, `skill_slash`, `skill_judgment`, `crystal_reform`, `parry_stance`) + `AutoGlowingGeoLayer` (`*_glowmask.png`) for dark glow & Iris Shaders Bloom (shaft/collars receive normal lighting).
   - Blockbench GeckoLib previews of all three are in `models/`. `tools/convert_model.ps1 -SourceDir <folder>` rebuilds every model file from the Blockbench sources.
3. **Minimalist Hotbar HUD & Keybind:**
   - Shows live crystal charge diamonds (`◆ ◆ ◇ ◇ ◇  9/15`) and cooldowns for Parry (`[V]`), Crescent Slash (`[RMB]`), and Air-Forged Judgment / Recall Burst (`[S+RMB]`) only while holding a White Scythe. A third line appears while Orbital Judgment lasts.
4. **Better Combat Soft-Dependency:**
   - All 3 tiers configured via `data/white_scythe/weapon_attributes/*.json` (`parent: bettercombat:scythe`, `attack_range: 4.0`, `two_handed: true`).

## Rules
- **Skills** never hit villagers, armor stands, calm iron golems, allays, owned pets, allies (same `/team`), or players while PvP is off, and walls stop them. A plain swing still hits anything.
- **Parry** only works against attacks (creatures and projectiles), not falls, fire, poison, drowning or hunger.
- **Combo** counts one hit per swing, however many targets it strikes.
- **Cooldowns** belong to the player, so a second scythe does not skip them.
- **Judgment Domain** ends early when its owner dies, leaves the dimension or plants another one. Overlapping domains do not stack.
- **Enchanting:** all three tiers are in `#minecraft:swords`.
- **Getting one:** the mod has no recipe or drop for the Dormant scythe, the Awakening Crystal or the Transcendent Core. The modpack hands them out (quests, loot or KubeJS).

## Build
```powershell
.\gradlew.bat build
```
Output JAR: `build/libs/white-scythe-core-1.2.1.jar`

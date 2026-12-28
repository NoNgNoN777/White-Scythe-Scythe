# White Scythe Core (`white_scythe`)

Core mod for the **White Scythe Magic** Co-op modpack (Minecraft `1.21.1` / NeoForge `21.1.268` / Java `21`), featuring the signature **White Scythe — เคียวพิพากษา (Design #7: Crystalline Air-Forged)**.

## Features (v1.1.0)
1. **3-Tier Awakening Progression (Smithing Table — Preserves 100% of Enchantments):**
   - **Tier I — Dormant (`white_scythe:white_scythe_dormant`):** Starter (`7.0` DMG, `800` durability), Passive Stages 1–2 (`+6 / +9`), Parry (`[R]`) 60% DR + `+1` hit.
   - **Tier II — Awakened (`white_scythe:white_scythe_awakened`):** Mid-Game (`9.5` DMG, `1800` durability), Passive Stages 1–5 (`+8/+12/+16/+20/+24`), Right-Click `White Crescent Slash`, Parry 100% block + `+3` hits (instant crystal counter detonation!). Upgraded via Smithing Table using `white_scythe:awakening_crystal` + `minecraft:amethyst_shard`.
   - **Tier III — Transcendent (`white_scythe:white_scythe`):** Endgame (`12.0` DMG, `3000` durability), all skills + `Shift+Right-Click` `Air-Forged Judgment` with **Recall Burst** (`+20%` DMG per recalled crystal), temporary **Crystal Pillars** (pure entity, zero block griefing), **Overcharge Aura** (hits 12–14), and Parry **Counter Shockwave**. Upgraded via Smithing Table using `white_scythe:transcendent_core` + `minecraft:nether_star`.
2. **GeckoLib 4.9.6 Animated Model & Selective Glowmask:**
   - 15 animated bone groups (`idle`, `skill_slash`, `skill_judgment`, `crystal_reform`, `parry_stance`) + `AutoGlowingGeoLayer` (`white_scythe_07_glowmask.png`) for dark glow & Iris Shaders Bloom (shaft/collars receive normal lighting).
   - Includes Blockbench GeckoLib preview file at `models/white_scythe_07_geckolib.bbmodel`.
3. **Minimalist Hotbar HUD & Keybind:**
   - Shows live crystal charge diamonds (`◆ ◆ ◇ ◇ ◇  9/15`) and cooldowns for Parry (`[R]`), Crescent Slash (`[RMB]`), and Air-Forged Judgment / Recall Burst (`[S+RMB]`) only while holding a White Scythe.
4. **Better Combat Soft-Dependency:**
   - All 3 tiers configured via `data/white_scythe/weapon_attributes/*.json` (`parent: bettercombat:scythe`, `attack_range: 4.0`, `two_handed: true`).

## Build
```powershell
.\gradlew.bat build
```
Output JAR: `build/libs/white-scythe-core-1.1.0.jar`

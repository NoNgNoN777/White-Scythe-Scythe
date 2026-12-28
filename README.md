# White Scythe Core (`white_scythe`)

Core mod for the **White Scythe Magic** modpack (Minecraft `1.21.1` / NeoForge `21.1.268` / Java `21`), featuring the signature weapon **White Scythe — เคียวพิพากษา (Design #7: Crystalline Air-Forged)**.

## Features
1. **GeckoLib 4.9.6 Animated Crystal Model:**
   - 15 animated bone groups (`hero_cube_1_shoulder`..`hero_cube_5_tip`, `hero_cube_top`, `hero_cube_under`, spikes, wisps, tip blade) floating and rotating smoothly in-game (`idle`, `skill_slash`, `skill_judgment`, `crystal_reform`).
   - Includes Blockbench GeckoLib preview file at `models/white_scythe_07_geckolib.bbmodel`.
2. **Selective Emissive Glowmask & Iris Shaders Bloom:**
   - Uses GeckoLib `AutoGlowingGeoLayer` + `white_scythe_07_glowmask.png`.
   - Only crystals, spikes, wisps, and blade tip glow in the dark; `shaft_and_collars` receives normal lighting and shadows.
3. **Better Combat Soft-Dependency:**
   - Configured via `data/white_scythe/weapon_attributes/white_scythe.json` (`parent: bettercombat:scythe`, `attack_range: 4.0`, `two_handed: true`). Runs cleanly with or without Better Combat installed.
4. **Signature Skills & Escalating Crystal Detonation (Configurable via `whitescythe-server.toml`):**
   - **Base Stats:** Attack Damage `12.0`, Attack Speed `1.2`, Durability `3000`.
   - **Passive — Judgment Mark:** Every 3rd hit detaches an increasingly larger crystal cube from the blade to fly into the target and detonate:
     - **3 Hits (Stage 1):** Tip cube (`+8.0` Magic DMG)
     - **6 Hits (Stage 2):** Lower blade cube (`+12.0` Magic DMG)
     - **9 Hits (Stage 3):** Mid blade cube (`+16.0` Magic DMG)
     - **12 Hits (Stage 4):** Upper blade cube (`+20.0` Magic DMG + shockwave ring)
     - **15 Hits (Stage 5 — Special Finisher):** Largest core shoulder cube (`+24.0` AoE Magic DMG + shockwave ring + pillar of light), then all 5 crystals reform onto the scythe.
   - **Right-Click — White Crescent Slash:** Piercing white-cyan crescent wave (`10.0` Magic DMG, `14` blocks, `5s` CD).
   - **Shift + Right-Click — Air-Forged Judgment:** Expanding crystal ring applying Slowness II (`3s`) + wide AoE cleave (`16.0` Magic DMG, `5.5` block radius, `18s` CD).

## Build
```powershell
.\gradlew.bat build
```
Output JAR: `build/libs/white-scythe-core-1.0.0.jar`

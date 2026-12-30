package magic.whitescythe.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class WhiteScytheConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.DoubleValue DORMANT_STAGE1_DAMAGE;
    public static final ModConfigSpec.DoubleValue DORMANT_STAGE2_DAMAGE;
    public static final ModConfigSpec.DoubleValue PASSIVE_STAGE1_DAMAGE;
    public static final ModConfigSpec.DoubleValue PASSIVE_STAGE2_DAMAGE;
    public static final ModConfigSpec.DoubleValue PASSIVE_STAGE3_DAMAGE;
    public static final ModConfigSpec.DoubleValue PASSIVE_STAGE4_DAMAGE;
    public static final ModConfigSpec.DoubleValue PASSIVE_STAGE5_DAMAGE;
    public static final ModConfigSpec.DoubleValue PASSIVE_STAGE5_AOE_RADIUS;
    public static final ModConfigSpec.IntValue PASSIVE_COMBO_TIMEOUT_SECONDS;

    public static final ModConfigSpec.DoubleValue CRESCENT_SLASH_DAMAGE;
    public static final ModConfigSpec.DoubleValue CRESCENT_SLASH_RANGE;
    public static final ModConfigSpec.IntValue CRESCENT_SLASH_COOLDOWN_SECONDS;

    public static final ModConfigSpec.DoubleValue AIR_FORGED_JUDGMENT_DAMAGE;
    public static final ModConfigSpec.DoubleValue AIR_FORGED_JUDGMENT_RADIUS;
    public static final ModConfigSpec.IntValue AIR_FORGED_JUDGMENT_SLOWNESS_SECONDS;
    public static final ModConfigSpec.IntValue AIR_FORGED_JUDGMENT_COOLDOWN_SECONDS;
    public static final ModConfigSpec.DoubleValue RECALL_BURST_BONUS_PER_CUBE;

    public static final ModConfigSpec.DoubleValue ORBITAL_DAMAGE;
    public static final ModConfigSpec.IntValue ORBITAL_DURATION_SECONDS;
    public static final ModConfigSpec.DoubleValue ORBITAL_DAMAGE_REDUCTION;
    public static final ModConfigSpec.DoubleValue ORBITAL_DAMAGE_BONUS;

    public static final ModConfigSpec.DoubleValue DOMAIN_RADIUS;
    public static final ModConfigSpec.IntValue DOMAIN_DURATION_SECONDS;
    public static final ModConfigSpec.IntValue DOMAIN_COOLDOWN_SECONDS;
    public static final ModConfigSpec.DoubleValue DOMAIN_VULNERABILITY;
    public static final ModConfigSpec.DoubleValue DOMAIN_EROSION_RATIO;

    public static final ModConfigSpec.IntValue PARRY_WINDOW_TICKS;
    public static final ModConfigSpec.IntValue PARRY_SUCCESS_COOLDOWN_SECONDS;
    public static final ModConfigSpec.IntValue PARRY_WHIFF_COOLDOWN_SECONDS;
    public static final ModConfigSpec.IntValue PARRY_COMBO_BONUS_HITS;

    public static final ModConfigSpec.BooleanValue AMBIENT_PARTICLES_ENABLED;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("passive_judgment_mark");
        DORMANT_STAGE1_DAMAGE = builder
                .comment("Dormant scythe: bonus magic damage of the 1st blade crystal at 3 hits.")
                .defineInRange("dormantStage1Damage", 6.0, 0.0, 500.0);
        DORMANT_STAGE2_DAMAGE = builder
                .comment("Dormant scythe: bonus magic damage of the 2nd blade crystal at 6 hits.")
                .defineInRange("dormantStage2Damage", 9.0, 0.0, 500.0);
        PASSIVE_STAGE1_DAMAGE = builder
                .comment("Bonus magic damage when the 1st (smallest) blade crystal detonates at 3 hits.")
                .defineInRange("stage1Damage", 8.0, 0.0, 500.0);
        PASSIVE_STAGE2_DAMAGE = builder
                .comment("Bonus magic damage when the 2nd blade crystal detonates at 6 hits.")
                .defineInRange("stage2Damage", 12.0, 0.0, 500.0);
        PASSIVE_STAGE3_DAMAGE = builder
                .comment("Bonus magic damage when the 3rd blade crystal detonates at 9 hits.")
                .defineInRange("stage3Damage", 16.0, 0.0, 500.0);
        PASSIVE_STAGE4_DAMAGE = builder
                .comment("Bonus magic damage when the 4th blade crystal detonates at 12 hits.")
                .defineInRange("stage4Damage", 20.0, 0.0, 500.0);
        PASSIVE_STAGE5_DAMAGE = builder
                .comment("Bonus magic damage when the 5th (largest) core crystal detonates as the Special Finisher at 15 hits.")
                .defineInRange("stage5FinisherDamage", 24.0, 0.0, 1000.0);
        PASSIVE_STAGE5_AOE_RADIUS = builder
                .comment("AoE crystal burst radius (in blocks) for the 15-hit Special Finisher.")
                .defineInRange("stage5AoeRadius", 5.0, 1.0, 24.0);
        PASSIVE_COMBO_TIMEOUT_SECONDS = builder
                .comment("Seconds without landing a hit before Judgment Mark resets and spent crystals reform.")
                .defineInRange("comboTimeoutSeconds", 10, 2, 120);
        builder.pop();

        builder.push("right_click_white_crescent_slash");
        CRESCENT_SLASH_DAMAGE = builder
                .comment("Magic damage dealt by White Crescent Slash.")
                .defineInRange("damage", 10.0, 0.0, 500.0);
        CRESCENT_SLASH_RANGE = builder
                .comment("Maximum travel distance (in blocks) of White Crescent Slash.")
                .defineInRange("range", 5.0, 2.0, 48.0);
        CRESCENT_SLASH_COOLDOWN_SECONDS = builder
                .comment("Cooldown (in seconds) of White Crescent Slash.")
                .defineInRange("cooldownSeconds", 5, 0, 120);
        builder.pop();

        builder.push("shift_right_click_air_forged_judgment");
        AIR_FORGED_JUDGMENT_DAMAGE = builder
                .comment("Magic damage dealt by Air-Forged Judgment.")
                .defineInRange("damage", 16.0, 0.0, 500.0);
        AIR_FORGED_JUDGMENT_RADIUS = builder
                .comment("Effect radius (in blocks) of Air-Forged Judgment.")
                .defineInRange("radius", 5.5, 1.5, 24.0);
        AIR_FORGED_JUDGMENT_SLOWNESS_SECONDS = builder
                .comment("Duration (in seconds) of Slowness II applied by Air-Forged Judgment.")
                .defineInRange("slownessSeconds", 3, 0, 60);
        AIR_FORGED_JUDGMENT_COOLDOWN_SECONDS = builder
                .comment("Cooldown (in seconds) of Air-Forged Judgment (Awakened). The Transcendent scythe uses judgment_domain.cooldownSeconds.")
                .defineInRange("cooldownSeconds", 18, 0, 300);
        RECALL_BURST_BONUS_PER_CUBE = builder
                .comment("Bonus damage multiplier per spent crystal recalled during Air-Forged Judgment (0.20 = +20% per cube).")
                .defineInRange("recallBurstBonusPerCube", 0.20, 0.0, 2.0);
        builder.pop();

        builder.push("orbital_judgment");
        ORBITAL_DAMAGE = builder
                .comment("Transcendent scythe: magic damage of each of the 5 crystals that follow your swings after the 15-hit finisher.")
                .defineInRange("crystalDamage", 8.0, 0.0, 500.0);
        ORBITAL_DURATION_SECONDS = builder
                .comment("Seconds the crystals circle the wielder before they fade.")
                .defineInRange("durationSeconds", 15, 1, 120);
        ORBITAL_DAMAGE_REDUCTION = builder
                .comment("Share of incoming damage removed while at least one crystal circles the wielder (0.20 = -20%).")
                .defineInRange("damageReduction", 0.20, 0.0, 0.9);
        ORBITAL_DAMAGE_BONUS = builder
                .comment("Extra damage dealt while at least one crystal circles the wielder (0.20 = +20%).")
                .defineInRange("damageBonus", 0.20, 0.0, 2.0);
        builder.pop();

        builder.push("judgment_domain");
        DOMAIN_RADIUS = builder
                .comment("Transcendent scythe: radius (in blocks) of the Judgment Domain planted by Shift + Right-Click.")
                .defineInRange("radius", 10.0, 2.0, 24.0);
        DOMAIN_DURATION_SECONDS = builder
                .comment("Seconds the Judgment Domain stays.")
                .defineInRange("durationSeconds", 15, 1, 120);
        DOMAIN_COOLDOWN_SECONDS = builder
                .comment("Cooldown (in seconds) of Shift + Right-Click on the Transcendent scythe.")
                .defineInRange("cooldownSeconds", 25, 0, 300);
        DOMAIN_VULNERABILITY = builder
                .comment("Extra damage foes in the domain take from every source, allies included (0.15 = +15%).")
                .defineInRange("vulnerability", 0.15, 0.0, 2.0);
        DOMAIN_EROSION_RATIO = builder
                .comment("Judgment Erosion: magic damage per second as a share of the wielder's current attack damage (0.12 = 12%).")
                .defineInRange("erosionRatio", 0.12, 0.0, 1.0);
        builder.pop();

        builder.push("parry");
        PARRY_WINDOW_TICKS = builder
                .comment("Active parry window in ticks (20 ticks = 1 second). Default: 20 ticks (1.0s).")
                .defineInRange("windowTicks", 20, 3, 40);
        PARRY_SUCCESS_COOLDOWN_SECONDS = builder
                .comment("Cooldown (in seconds) after landing a Perfect Parry.")
                .defineInRange("successCooldownSeconds", 3, 0, 60);
        PARRY_WHIFF_COOLDOWN_SECONDS = builder
                .comment("Cooldown (in seconds) when a Parry window expires without blocking an attack.")
                .defineInRange("whiffCooldownSeconds", 6, 0, 60);
        PARRY_COMBO_BONUS_HITS = builder
                .comment("Combo hits awarded on Perfect Parry for Awakened & Transcendent tiers (3 = instant crystal counter detonation).")
                .defineInRange("comboBonusHits", 3, 0, 15);
        builder.pop();

        builder.push("visuals");
        AMBIENT_PARTICLES_ENABLED = builder
                .comment("Whether holding the White Scythe emits soft white-cyan crystalline glints.")
                .define("ambientParticlesEnabled", true);
        builder.pop();

        SPEC = builder.build();
    }

    private WhiteScytheConfig() {}

    public static double getOrDefault(ModConfigSpec.DoubleValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static int getOrDefault(ModConfigSpec.IntValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static boolean getOrDefault(ModConfigSpec.BooleanValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }
}

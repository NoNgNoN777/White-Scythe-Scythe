package magic.whitescythe.item;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

/**
 * Defines the 3 Awakening Tiers of the White Scythe:
 * 1. DORMANT (Starter): 7.0 DMG, 800 durability, Passive Stages 1-2, Parry 60% DR (+1 hit)
 * 2. AWAKENED (Mid-Game): 9.5 DMG, 1800 durability, the full skill kit: Passive Stages 1-5 with Overcharge and Pillars,
 *    Crescent Slash, Air-Forged Judgment + Recall Burst, Parry 100% (+3 hits counter) with Counter Shockwave
 * 3. TRANSCENDENT (Endgame): 12.0 DMG, 3000 durability, the Awakened kit + Orbital Judgment + Judgment Domain
 */
public enum ScytheTier {
    DORMANT(
            1, 7.0, 1.2, 800, 12, Rarity.UNCOMMON, "white_scythe_dormant",
            2, false, false, false, false,
            0.60f, 1, false,
            false, false
    ),
    AWAKENED(
            2, 9.5, 1.2, 1800, 15, Rarity.RARE, "white_scythe_07",
            5, true, true, true, true,
            1.00f, 3, true,
            false, false
    ),
    TRANSCENDENT(
            3, 12.0, 1.2, 3000, 18, Rarity.EPIC, "white_scythe_transcendent",
            5, true, true, true, true,
            1.00f, 3, true,
            true, true
    );

    public final int level;
    public final double attackDamage;
    public final double attackSpeed;
    public final int durability;
    public final int enchantability;
    public final Rarity rarity;
    /** Name shared by the tier's GeckoLib model, animation and texture files. */
    public final String modelName;
    public final int maxPassiveStages;
    public final boolean hasCrescentSlash;
    public final boolean hasAirForgedJudgment;
    public final boolean hasCrystalPillars;
    public final boolean hasOverchargeAura;
    public final float parryDamageReduction;
    public final int parryComboBonus;
    public final boolean parryCounterWave;
    public final boolean hasOrbitalJudgment;
    public final boolean hasJudgmentDomain;
    private final Tier vanillaTier;

    ScytheTier(int level, double attackDamage, double attackSpeed, int durability, int enchantability,
               Rarity rarity, String modelName, int maxPassiveStages, boolean hasCrescentSlash, boolean hasAirForgedJudgment,
               boolean hasCrystalPillars, boolean hasOverchargeAura, float parryDamageReduction,
               int parryComboBonus, boolean parryCounterWave, boolean hasOrbitalJudgment, boolean hasJudgmentDomain) {
        this.level = level;
        this.attackDamage = attackDamage;
        this.attackSpeed = attackSpeed;
        this.durability = durability;
        this.enchantability = enchantability;
        this.rarity = rarity;
        this.modelName = modelName;
        this.maxPassiveStages = maxPassiveStages;
        this.hasCrescentSlash = hasCrescentSlash;
        this.hasAirForgedJudgment = hasAirForgedJudgment;
        this.hasCrystalPillars = hasCrystalPillars;
        this.hasOverchargeAura = hasOverchargeAura;
        this.parryDamageReduction = parryDamageReduction;
        this.parryComboBonus = parryComboBonus;
        this.parryCounterWave = parryCounterWave;
        this.hasOrbitalJudgment = hasOrbitalJudgment;
        this.hasJudgmentDomain = hasJudgmentDomain;
        this.vanillaTier = new Tier() {
            @Override
            public int getUses() {
                return durability;
            }

            @Override
            public float getSpeed() {
                return 6.0f + level * 1.2f;
            }

            @Override
            public float getAttackDamageBonus() {
                return 0.0f;
            }

            @Override
            public @NotNull TagKey<Block> getIncorrectBlocksForDrops() {
                return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
            }

            @Override
            public int getEnchantmentValue() {
                return enchantability;
            }

            @Override
            public @NotNull Ingredient getRepairIngredient() {
                return Ingredient.of(Items.AMETHYST_SHARD, Items.QUARTZ);
            }
        };
    }

    public Tier asVanillaTier() {
        return this.vanillaTier;
    }

    public int maxComboHits() {
        return this.maxPassiveStages * 3;
    }
}

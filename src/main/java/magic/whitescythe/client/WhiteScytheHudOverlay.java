package magic.whitescythe.client;

import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.combat.ScytheCooldowns;
import magic.whitescythe.config.WhiteScytheConfig;
import magic.whitescythe.entity.OrbitalCrystalEntity;
import magic.whitescythe.item.ScytheTier;
import magic.whitescythe.item.WhiteScytheItem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;

/**
 * Minimalist HUD above the hotbar rendered only while holding any White Scythe.
 * Displays:
 *  - Crystal indicators (◆ ready / ◇ spent) + combo count (e.g. 9/15)
 *  - Live cooldown / ready status for Parry [V], Crescent Slash [RMB], and Air-Forged Judgment / Recall Burst [S+RMB]
 *  - Orbital Judgment while its crystals circle the wielder: crystals left, buff and time
 */
public final class WhiteScytheHudOverlay implements LayeredDraw.Layer {
    public static final WhiteScytheHudOverlay INSTANCE = new WhiteScytheHudOverlay();

    private WhiteScytheHudOverlay() {}

    @Override
    public void render(GuiGraphics gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isSpectator() || mc.options.hideGui || mc.level == null) {
            return;
        }

        ItemStack stack = player.getMainHandItem();
        boolean isMainHand = stack.getItem() instanceof WhiteScytheItem;
        if (!isMainHand) {
            stack = player.getOffhandItem();
            if (!(stack.getItem() instanceof WhiteScytheItem)) {
                return;
            }
        }

        WhiteScytheItem scythe = (WhiteScytheItem) stack.getItem();
        ScytheTier tier = scythe.getScytheTier();
        Font font = mc.font;
        long now = mc.level.getGameTime();
        ScytheCooldowns cooldowns = ScytheCooldowns.of(player);

        int spent = stack.getOrDefault(WhiteScytheCore.SPENT_CUBES.get(), 0);
        int combo = stack.getOrDefault(WhiteScytheCore.COMBO_HITS.get(), 0);
        int maxStages = tier.maxPassiveStages;
        int maxHits = tier.maxComboHits();
        boolean overcharged = tier.hasOverchargeAura && combo >= 12;

        // Row 1: Crystal diamonds (◆ ready, ◇ spent) + combo counter
        StringBuilder diamonds = new StringBuilder();
        for (int i = 0; i < maxStages; i++) {
            // Left-to-right shows crystals from smallest to largest; spent ones turn hollow ◇
            diamonds.append(i < spent ? "◇" : "◆");
            if (i < maxStages - 1) {
                diamonds.append(" ");
            }
        }
        String row1 = diamonds + "  " + combo + "/" + maxHits;

        // Row 2: Compact skill status line
        String parryKey = WhiteScytheClientEvents.PARRY_KEY.getTranslatedKeyMessage().getString().toUpperCase();
        long parryActiveUntil = cooldowns.parryActiveUntil();
        long parryCdUntil = cooldowns.parryUntil();

        String parryText;
        if (!isMainHand) {
            parryText = "[" + parryKey + "] --";
        } else if (now < parryActiveUntil && parryActiveUntil > 0) {
            parryText = "[" + parryKey + "] PARRY!";
        } else if (now < parryCdUntil) {
            parryText = "[" + parryKey + "] " + fmtSec(parryCdUntil - now);
        } else {
            parryText = "[" + parryKey + "] OK";
        }

        StringBuilder row2Builder = new StringBuilder(parryText);

        if (tier.hasCrescentSlash) {
            long slashCd = cooldowns.slashUntil();
            row2Builder.append("  |  [RMB] ");
            row2Builder.append(now < slashCd ? fmtSec(slashCd - now) : "OK");
        }

        if (tier.hasAirForgedJudgment) {
            long judgeCd = cooldowns.judgmentUntil();
            row2Builder.append("  |  [S+RMB] ");
            if (now < judgeCd) {
                row2Builder.append(fmtSec(judgeCd - now));
            } else if (WhiteScytheItem.recallableCubes(stack) > 0) {
                int pct = (int) Math.round(WhiteScytheItem.recallableCubes(stack) * WhiteScytheConfig.getOrDefault(WhiteScytheConfig.RECALL_BURST_BONUS_PER_CUBE) * 100.0);
                row2Builder.append("RECALL +").append(pct).append("%");
            } else {
                row2Builder.append("OK");
            }
        }

        String row2 = row2Builder.toString();

        // Row 3: Orbital Judgment, only while it lasts
        List<OrbitalCrystalEntity> orbit = tier.hasOrbitalJudgment ? OrbitalCrystalEntity.orbiting(player) : List.of();
        Component row3 = orbit.isEmpty() ? null : Component.translatable("hud.white_scythe.orbital",
                "✦".repeat(orbit.size()),
                Math.round(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.ORBITAL_DAMAGE_BONUS) * 100.0),
                Math.round(WhiteScytheConfig.getOrDefault(WhiteScytheConfig.ORBITAL_DAMAGE_REDUCTION) * 100.0),
                fmtSec(orbit.getFirst().getEndAt() - now));
        int w3 = row3 == null ? 0 : font.width(row3);

        int w1 = font.width(row1);
        int w2 = font.width(row2);
        int boxW = Math.max(w3, Math.max(w1, w2)) + 12;
        int boxH = row3 == null ? 24 : 34;

        int cx = gui.guiWidth() / 2;
        // Sit above the action bar message, which itself moves up with extra rows of hearts or armor
        int rows = Math.max(mc.gui.leftHeight, mc.gui.rightHeight);
        int top = gui.guiHeight() - Math.max(rows + 9, 68) - 7 - boxH;
        int left = cx - boxW / 2;

        // Subtle translucent dark-blue backdrop with thin crystalline border
        int borderColor = overcharged ? 0xCC7BE8FF : 0x8858A8CC;
        gui.fill(left, top, left + boxW, top + boxH, 0x66081018);
        gui.fill(left, top, left + boxW, top + 1, borderColor);
        gui.fill(left, top + boxH - 1, left + boxW, top + boxH, borderColor);

        int row1Color = overcharged ? 0xFF8BF5FF : 0xFFE8FAFF;
        int row2Color = (isMainHand && now < parryActiveUntil && parryActiveUntil > 0) ? 0xFFFFE57F : 0xFFB8DCEB;

        gui.drawString(font, row1, cx - w1 / 2, top + 3, row1Color, true);
        gui.drawString(font, row2, cx - w2 / 2, top + 13, row2Color, true);
        if (row3 != null) {
            gui.drawString(font, row3, cx - w3 / 2, top + 23, 0xFF8BF5FF, true);
        }
    }

    private static String fmtSec(long ticksLeft) {
        double secs = Math.max(0.1, ticksLeft / 20.0);
        return String.format(Locale.ROOT, "%.1fs", secs);
    }
}

package magic.whitescythe.client;

import dev.kosmx.playerAnim.api.IPlayable;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IActualAnimation;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import magic.whitescythe.WhiteScytheCore;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Optional client bridge to PlayerAnimator (bundled with Better Combat).
 * Plays a real two-handed arm + weapon guard animation in Third-Person (F5) during the Parry window,
 * while leaving First-Person to {@link WhiteScytheRenderer}.
 * Never class-loaded unless {@code playeranimator} is installed.
 */
final class ParryPlayerAnimator {
    private static final ResourceLocation LAYER_ID = WhiteScytheCore.id("parry");
    private static final ResourceLocation PARRY_ANIM_ID = WhiteScytheCore.id("parry_stance");
    /** Above Better Combat's idle (1000) and attack (2000) layers so Parry cleanly raises both arms. */
    private static final int LAYER_PRIORITY = 2500;

    private ParryPlayerAnimator() {}

    static void register() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                LAYER_ID, LAYER_PRIORITY, player -> new ModifierLayer<>());
    }

    @SuppressWarnings("unchecked")
    static void update(AbstractClientPlayer player, boolean parrying) {
        IAnimation raw = PlayerAnimationAccess.getPlayerAssociatedData(player).get(LAYER_ID);
        if (!(raw instanceof ModifierLayer<?> rawLayer)) {
            return;
        }
        ModifierLayer<IAnimation> layer = (ModifierLayer<IAnimation>) rawLayer;
        boolean playing = layer.getAnimation() != null;

        if (parrying && !playing) {
            IPlayable playable = PlayerAnimationRegistry.getAnimation(PARRY_ANIM_ID);
            if (playable == null) {
                return;
            }
            IActualAnimation<?> anim = playable.playAnimation();
            anim.setFirstPersonMode(FirstPersonMode.DISABLED);
            layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(2, Ease.OUTQUAD), anim);
        } else if (!parrying && playing) {
            layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, Ease.OUTQUAD), null);
        }
    }
}

package magic.whitescythe;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** The scythe's own sounds. Each one is a finished mix, so every action plays a single sound. */
public final class ScytheSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, WhiteScytheCore.MOD_ID);

    // The two swing sounds are played by Better Combat through data/white_scythe/weapon_attributes
    public static final DeferredHolder<SoundEvent, SoundEvent> SCYTHE_SWING = register("scythe_swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCYTHE_SLAM = register("scythe_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCYTHE_HIT = register("scythe_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUDGMENT_MARK = register("judgment_mark");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRYSTAL_LAUNCH = register("crystal_launch");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRYSTAL_REFORM = register("crystal_reform");
    public static final DeferredHolder<SoundEvent, SoundEvent> PARRY_GUARD = register("parry_guard");
    public static final DeferredHolder<SoundEvent, SoundEvent> PARRY_PERFECT = register("parry_perfect");
    public static final DeferredHolder<SoundEvent, SoundEvent> PARRY_SHOCKWAVE = register("parry_shockwave");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRESCENT_SLASH = register("crescent_slash");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRESCENT_HIT = register("crescent_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_FORGED_JUDGMENT = register("air_forged_judgment");
    public static final DeferredHolder<SoundEvent, SoundEvent> RECALL_BURST = register("recall_burst");

    private static final List<DeferredHolder<SoundEvent, SoundEvent>> CRYSTAL_BURSTS = List.of(
            register("crystal_burst_1"),
            register("crystal_burst_2"),
            register("crystal_burst_3"),
            register("crystal_burst_4"),
            register("crystal_burst_5"));

    private ScytheSounds() {}

    /** Detonation sound of a crystal stage (1..5). */
    public static DeferredHolder<SoundEvent, SoundEvent> crystalBurst(int stage) {
        return CRYSTAL_BURSTS.get(Math.max(1, Math.min(CRYSTAL_BURSTS.size(), stage)) - 1);
    }

    /** Plays a sound for everyone nearby. A volume above 1 is not louder, it only carries further. */
    public static void play(ServerLevel level, Vec3 pos, DeferredHolder<SoundEvent, SoundEvent> sound,
                            float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound.get(), SoundSource.PLAYERS, volume, pitch);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(WhiteScytheCore.id(name)));
    }
}

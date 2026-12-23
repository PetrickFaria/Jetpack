package br.com.petrickfaria.jetpack.registry;

import br.com.petrickfaria.jetpack.JetpackMod;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, JetpackMod.MOD_ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> JETPACK_TURBINE = SOUNDS.register("jetpack_turbine",
            () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(JetpackMod.MOD_ID, "jetpack_turbine")));

    private ModSounds() {}
}

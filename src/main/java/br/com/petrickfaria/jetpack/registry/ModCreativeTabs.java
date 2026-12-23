package br.com.petrickfaria.jetpack.registry;

import br.com.petrickfaria.jetpack.JetpackMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, JetpackMod.MOD_ID);

    public static final java.util.function.Supplier<CreativeModeTab> JETPACK = TABS.register("jetpack", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.jetpack.jetpack"))
            .icon(() -> new ItemStack(ModItems.WOOD.get()))
            .displayItems((parameters, output) -> ModItems.ITEMS.getEntries()
                    .forEach(item -> output.accept(item.get())))
            .build());

    private ModCreativeTabs() {}
}

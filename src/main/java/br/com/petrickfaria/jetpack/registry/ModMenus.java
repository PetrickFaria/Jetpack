package br.com.petrickfaria.jetpack.registry;

import br.com.petrickfaria.jetpack.JetpackMod;
import br.com.petrickfaria.jetpack.menu.JetpackFuelMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, JetpackMod.MOD_ID);
    public static final DeferredHolder<MenuType<?>, MenuType<JetpackFuelMenu>> FUEL = MENUS.register("fuel", () -> IMenuTypeExtension.create(JetpackFuelMenu::new));
    private ModMenus() {}
}

package br.com.petrickfaria.jetpack;

import br.com.petrickfaria.jetpack.registry.ModItems;
import br.com.petrickfaria.jetpack.network.JetpackNetwork;
import br.com.petrickfaria.jetpack.registry.ModMenus;
import br.com.petrickfaria.jetpack.registry.ModSounds;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import br.com.petrickfaria.jetpack.registry.ModCreativeTabs;
import br.com.petrickfaria.jetpack.item.JetpackItem;

@Mod(JetpackMod.MOD_ID)
public final class JetpackMod {
    public static final String MOD_ID = "jetpack";

    public JetpackMod(IEventBus bus) {
        JetpackItem.COMPONENTS.register(bus);
        ModItems.ITEMS.register(bus);
        ModMenus.MENUS.register(bus);
        ModSounds.SOUNDS.register(bus);
        ModCreativeTabs.TABS.register(bus);
        bus.addListener(JetpackNetwork::register);
        bus.addListener(JetpackItem::registerCapabilities);
    }
}

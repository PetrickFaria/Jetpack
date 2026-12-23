package br.com.petrickfaria.jetpack.registry;

import br.com.petrickfaria.jetpack.JetpackMod;
import br.com.petrickfaria.jetpack.item.JetpackItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JetpackMod.MOD_ID);
    public static final DeferredItem<JetpackItem> WOOD = register("wood", "Madeira", 5);
    public static final DeferredItem<JetpackItem> IRON = register("iron", "Ferro", 10);
    public static final DeferredItem<JetpackItem> GOLD = register("gold", "Ouro", 15);
    public static final DeferredItem<JetpackItem> EMERALD = register("emerald", "Esmeralda", 20);
    public static final DeferredItem<JetpackItem> DIAMOND = register("diamond", "Diamante", 25);
    public static final DeferredItem<JetpackItem> NETHERITE = register("netherite", "Netherita", 50);

    private static DeferredItem<JetpackItem> register(String name, String materialName, int maxHeight) {
        return ITEMS.registerItem("jetpack_" + name, properties -> new JetpackItem(maxHeight, properties, materialName), properties -> properties.stacksTo(1));
    }
    private ModItems() {}
}

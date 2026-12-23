package br.com.petrickfaria.jetpack.client;

import br.com.petrickfaria.jetpack.JetpackMod;
import br.com.petrickfaria.jetpack.item.JetpackItem;
import br.com.petrickfaria.jetpack.network.JetpackNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = JetpackMod.MOD_ID, value = Dist.CLIENT)
public final class JetpackClientUi {
    private static final int SLOT_SIZE = JetpackInventorySlots.EQUIPMENT_SLOT_SIZE;

    @SubscribeEvent
    public static void renderInventorySlot(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen screen)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        int x = screen.getGuiLeft() + JetpackInventorySlots.EQUIPMENT_SLOT_X;
        int y = screen.getGuiTop() + JetpackInventorySlots.EQUIPMENT_SLOT_Y;
        var pose = event.getGuiGraphics();
        // Keep the approved slot bounds/position while giving its inset a subtle
        // steel bevel and a tiny redstone-burner mark when it is empty.
        pose.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0xFF171A1D);
        pose.fill(x + 1, y + 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, 0xFF91999C);
        pose.fill(x + 1, y + SLOT_SIZE - 2, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, 0xFF292D30);
        pose.fill(x + 2, y + 2, x + SLOT_SIZE - 2, y + SLOT_SIZE - 2, 0xFF34383B);
        pose.fill(x + 3, y + 3, x + SLOT_SIZE - 3, y + SLOT_SIZE - 3, 0xFF3F3F3F);
        pose.fill(x + 3, y + 3, x + SLOT_SIZE - 3, y + 4, 0xFF575B5D);
        pose.fill(x + 3, y + SLOT_SIZE - 4, x + SLOT_SIZE - 3, y + SLOT_SIZE - 3, 0xFF7A2422);
        ItemStack pack = JetpackClientState.getEquipment(mc.player.getId());
        if (!pack.isEmpty()) {
            pose.renderItem(pack, x + 1, y + 1);
            pose.renderItemDecorations(mc.font, pack, x + 1, y + 1);
        } else {
            // Low-contrast twin thrusters identify the auxiliary equipment slot
            // without competing with the vanilla armor slots around it.
            pose.fill(x + 5, y + 6, x + 8, y + 12, 0xFF252A2D);
            pose.fill(x + 10, y + 6, x + 13, y + 12, 0xFF252A2D);
            pose.fill(x + 6, y + 6, x + 7, y + 10, 0xFF81898C);
            pose.fill(x + 11, y + 6, x + 12, y + 10, 0xFF81898C);
            pose.fill(x + 8, y + 8, x + 10, y + 11, 0xFF782321);
            pose.fill(x + 8, y + 8, x + 9, y + 9, 0xFFB83A32);
        }
    }

    @SubscribeEvent
    public static void clickInventorySlot(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen screen)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        boolean overEquipmentSlot = JetpackInventorySlots.isEquipmentSlotAtOrigin(
                screen.getGuiLeft(), screen.getGuiTop(), event.getMouseX(), event.getMouseY());

        if (overEquipmentSlot && event.getButton() == 0 && event.getMouseButtonEvent().hasShiftDown()) {
            event.setCanceled(true);
            ClientPacketDistributor.sendToServer(new JetpackNetwork.ShiftClickUnequip());
            return;
        }

        if (overEquipmentSlot && event.getButton() == 1) {
            event.setCanceled(true);
            ClientPacketDistributor.sendToServer(new JetpackNetwork.OpenFuelFromEquipment());
            return;
        }

        if (event.getButton() == 0 && event.getMouseButtonEvent().hasShiftDown()) {
            int menuSlot = inventorySlotAt(screen, event.getMouseX(), event.getMouseY());
            ItemStack source = stackForInventoryMenuSlot(mc.player.getInventory(), menuSlot);
            if (source.getItem() instanceof JetpackItem) {
                ItemStack equipped = JetpackClientState.getEquipment(mc.player.getId());
                if (equipped.isEmpty()) {
                    event.setCanceled(true);
                    ClientPacketDistributor.sendToServer(new JetpackNetwork.ShiftClickEquip(menuSlot));
                }
                return;
            }
        }

        if (event.getButton() == 1) {
            int menuSlot = inventorySlotAt(screen, event.getMouseX(), event.getMouseY());
            ItemStack source = stackForInventoryMenuSlot(mc.player.getInventory(), menuSlot);
            if (source.getItem() instanceof JetpackItem) {
                event.setCanceled(true);
                ClientPacketDistributor.sendToServer(new JetpackNetwork.OpenFuelFromInventory(menuSlot));
                return;
            }
        }

        if (event.getButton() != 0) return;
        if (!overEquipmentSlot) return;
        event.setCanceled(true);
        ClientPacketDistributor.sendToServer(new JetpackNetwork.EquipmentClick());
    }

    /** Maps only the vanilla player inventory grid; other mod container layouts are left untouched. */
    private static int inventorySlotAt(InventoryScreen screen, double mouseX, double mouseY) {
        return JetpackInventorySlots.menuSlotAtOrigin(screen.getGuiLeft(), screen.getGuiTop(), mouseX, mouseY);
    }

    private static ItemStack stackForInventoryMenuSlot(net.minecraft.world.entity.player.Inventory inventory, int menuSlot) {
        if (menuSlot >= 9 && menuSlot <= 35) return inventory.getItem(menuSlot);
        if (menuSlot >= 36 && menuSlot <= 44) return inventory.getItem(menuSlot - 36);
        return ItemStack.EMPTY;
    }

    @SubscribeEvent
    public static void renderHud(RenderGuiLayerEvent.Post event) {
        if (!VanillaGuiLayers.HOTBAR.equals(event.getName())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        ItemStack pack = JetpackClientState.getEquipment(mc.player.getId());
        if (!(pack.getItem() instanceof JetpackItem)) return;
        int energy = JetpackItem.energy(pack);
        float fraction = Math.max(0.0F, Math.min(1.0F, energy / (float) JetpackItem.CAPACITY));
        int x = event.getGuiGraphics().guiWidth() - 126;
        int y = 10;
        var pose = event.getGuiGraphics();
        String title = "Jetpack";
        int titleX = x + (96 - mc.font.width(title)) / 2;
        drawOutlinedText(mc, pose, title, titleX, y);
        var flight = JetpackClientState.getFlight(mc.player.getId());
        boolean controlledDescent = !flight.active()
                && mc.player.isShiftKeyDown()
                && !mc.player.onGround()
                && !mc.player.isCreative()
                && !mc.player.isSpectator()
                && energy > 0;
        boolean active = flight.active() || controlledDescent;
        int barY = y + 12;
        pose.fill(x - 1, barY - 1, x + 97, barY + 11, 0xFF15191D);
        pose.fill(x, barY, x + 96, barY + 10, 0xFF9AA1A3);
        pose.fill(x + 1, barY + 1, x + 95, barY + 9, 0xFF272C30);
        pose.fill(x + 2, barY + 2, x + 94, barY + 8, 0xFF681719);
        int fill = Math.round(92 * fraction);
        if (fill > 0) {
            pose.fill(x + 2, barY + 2, x + 2 + fill, barY + 8,
                    active ? 0xFFF0443F : 0xFFCF2929);
            pose.fill(x + 2, barY + 2, x + 2 + fill, barY + 3,
                    active ? 0xFFFFB0A3 : 0xFFFF7A70);
            pose.fill(x + 2, barY + 7, x + 2 + fill, barY + 8,
                    active ? 0xFFC52B32 : 0xFF9E1C21);
        }
        for (int tick = 1; tick < 10; tick++) {
            int tickX = x + 2 + tick * 9;
            if (tickX < x + 2 + fill) pose.fill(tickX, barY + 3, tickX + 1, barY + 7,
                    active ? 0xFF9E2828 : 0xFF762020);
        }
        drawOutlinedText(mc, pose, Math.round(fraction * 100) + "%", x + 101, barY + 1);
    }

    private static void drawOutlinedText(Minecraft mc, GuiGraphics pose,
                                         String text, int x, int y) {
        pose.drawString(mc.font, text, x - 1, y, 0xFF000000, false);
        pose.drawString(mc.font, text, x + 1, y, 0xFF000000, false);
        pose.drawString(mc.font, text, x, y - 1, 0xFF000000, false);
        pose.drawString(mc.font, text, x, y + 1, 0xFF000000, false);
        pose.drawString(mc.font, text, x, y, 0xFFFFFFFF, false);
    }

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        JetpackClientState.clear();
    }

    private JetpackClientUi() {}
}

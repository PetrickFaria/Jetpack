package br.com.petrickfaria.jetpack.client;

/** Hit-test helper for the vanilla player inventory grid; contains no client rendering dependencies. */
public final class JetpackInventorySlots {
    public static final int EQUIPMENT_SLOT_X = 78;
    public static final int EQUIPMENT_SLOT_Y = 26;
    public static final int EQUIPMENT_SLOT_SIZE = 18;

    public static int equipmentSlotLeft(int guiWidth) {
        return (guiWidth - 176) / 2 + EQUIPMENT_SLOT_X;
    }

    public static int equipmentSlotTop(int guiHeight) {
        return (guiHeight - 166) / 2 + EQUIPMENT_SLOT_Y;
    }

    public static boolean isEquipmentSlotAt(int guiWidth, int guiHeight, double mouseX, double mouseY) {
        return isEquipmentSlotAtOrigin((guiWidth - 176) / 2, (guiHeight - 166) / 2, mouseX, mouseY);
    }

    static boolean isEquipmentSlotAtOrigin(int originX, int originY, double mouseX, double mouseY) {
        int left = originX + EQUIPMENT_SLOT_X;
        int top = originY + EQUIPMENT_SLOT_Y;
        return mouseX >= left && mouseX < left + EQUIPMENT_SLOT_SIZE
                && mouseY >= top && mouseY < top + EQUIPMENT_SLOT_SIZE;
    }

    public static int menuSlotAt(int guiWidth, int guiHeight, double mouseX, double mouseY) {
        return menuSlotAtOrigin((guiWidth - 176) / 2, (guiHeight - 166) / 2, mouseX, mouseY);
    }

    static int menuSlotAtOrigin(int left, int top, double mouseX, double mouseY) {
        int column = (int) Math.floor((mouseX - left - 8) / 18.0D);
        if (column < 0 || column >= 9) return -1;
        double relativeY = mouseY - top - 84;
        if (relativeY >= 0.0D && relativeY < 54.0D) {
            int row = (int) Math.floor(relativeY / 18.0D);
            return 9 + row * 9 + column;
        }
        relativeY = mouseY - top - 142;
        if (relativeY >= 0.0D && relativeY < 18.0D) return 36 + column;
        return -1;
    }

    private JetpackInventorySlots() {}
}

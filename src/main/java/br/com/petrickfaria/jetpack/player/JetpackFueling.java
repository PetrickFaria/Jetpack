package br.com.petrickfaria.jetpack.player;

import br.com.petrickfaria.jetpack.JetpackMod;
import br.com.petrickfaria.jetpack.item.JetpackItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Server-owned furnace-style ER charging state, saved on the jetpack item itself. */
@EventBusSubscriber(modid = JetpackMod.MOD_ID)
public final class JetpackFueling {
    private static final String FUEL_TAG = "JetpackFuel";
    private static final String BURN_LEFT = "JetpackBurnLeft";
    private static final String BURN_TOTAL = "JetpackBurnTotal";
    private static final String BURN_VALUE = "JetpackBurnEnergy";
    private static final String BURN_FRACTION = "JetpackBurnFraction";
    private static final double FE_PER_BURN_TICK = JetpackItem.COAL_ENERGY / 1600.0D;
    private static final int REFUEL_THRESHOLD = JetpackItem.CAPACITY * 95 / 100;
    // 1600 furnace burn ticks per coal are processed across 10 game ticks.
    // Twenty coals charge 6000 FE in 200 ticks (10 seconds at 20 TPS).
    static final int BURN_TICKS_PER_GAME_TICK = 160;

    public static double energyForBurnTicks(int burnTicks) {
        return Math.max(0, burnTicks) * FE_PER_BURN_TICK;
    }

    /** ER delivered during one game tick when fuel burn is accelerated to a 10-second full charge. */
    public static double energyForGameTick(double fuelEnergy, int totalBurnTicks, int burnTicksLeft) {
        if (fuelEnergy <= 0.0D || totalBurnTicks <= 0 || burnTicksLeft <= 0) return 0.0D;
        int consumedBurnTicks = Math.min(BURN_TICKS_PER_GAME_TICK, burnTicksLeft);
        return fuelEnergy * consumedBurnTicks / totalBurnTicks;
    }

    /**
     * Adds this tick's duration-proportional fuel credit to its persisted fractional carry.
     * Cached legacy burn values are deliberately excluded: duration is the source of truth.
     */
    public static double accumulatedCreditForGameTick(int totalBurnTicks, int burnTicksLeft, double savedFraction) {
        double budget = energyForBurnTicks(totalBurnTicks);
        double credit = energyForGameTick(budget, totalBurnTicks, burnTicksLeft);
        // For coal/charcoal the accelerated credit per game tick is stable (30 FE).
        // Any larger carry could not have been produced by a valid prior tick.
        if (!Double.isFinite(savedFraction) || savedFraction < 0.0D || savedFraction > credit + 1.0E-7D)
            savedFraction = 0.0D;
        return savedFraction + credit;
    }

    /** A fresh coal is only started at or below 95%; a running coal may finish its burn. */
    public static boolean mayConsumeNextFuel(int energy) {
        return energy <= REFUEL_THRESHOLD;
    }

    public static boolean isFuel(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return isAllowedFuelId(id);
    }

    public static boolean isAllowedFuelId(Identifier id) {
        return id != null && "minecraft".equals(id.getNamespace())
                && ("coal".equals(id.getPath()) || "charcoal".equals(id.getPath()));
    }

    public static ItemStack getFuel(ItemStack jetpack, HolderLookup.Provider registries) {
        return JetpackEquipment.readStack(JetpackItem.data(jetpack), FUEL_TAG, registries);
    }

    public static int burnLeft(ItemStack jetpack) {
        return JetpackItem.data(jetpack).getIntOr(BURN_LEFT, 0);
    }

    public static int burnTotal(ItemStack jetpack) {
        return JetpackItem.data(jetpack).getIntOr(BURN_TOTAL, 0);
    }

    private static void writeFuel(CompoundTag tag, ItemStack fuel, HolderLookup.Provider registries) {
        if (fuel.isEmpty()) tag.remove(FUEL_TAG);
        else JetpackEquipment.writeStack(tag, FUEL_TAG, fuel, registries);
    }

    public static void setFuel(Player player, UUID id, ItemStack fuel) {
        if (!fuel.isEmpty() && !isFuel(fuel)) return;
        ItemStack host = findHost(player, id);
        if (host.isEmpty()) return;
        ItemStack stored = fuel.copyWithCount(Math.min(fuel.getCount(), fuel.getMaxStackSize()));
        CustomData.update(DataComponents.CUSTOM_DATA, host,
                tag -> writeFuel(tag, stored, player.registryAccess()));
        saveHost(player, id, host);
    }

    public static ItemStack findHost(Player player, UUID id) {
        ItemStack equipped = JetpackEquipment.get(player);
        if (matches(equipped, id)) return equipped;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) if (matches(stack, id)) return stack;
        ItemStack offhand = player.getOffhandItem();
        if (matches(offhand, id)) return offhand;
        return ItemStack.EMPTY;
    }

    public static void saveHost(Player player, UUID id, ItemStack host) {
        ItemStack equipped = JetpackEquipment.get(player);
        if (matches(equipped, id)) {
            JetpackEquipment.save(player, host);
            player.getInventory().setChanged();
            return;
        }
        for (int i = 0; i < player.getInventory().getNonEquipmentItems().size(); i++) {
            if (matches(player.getInventory().getNonEquipmentItems().get(i), id)) {
                player.getInventory().setItem(i, host);
                player.getInventory().setChanged();
                return;
            }
        }
        if (matches(player.getOffhandItem(), id)) {
            player.setItemInHand(InteractionHand.OFF_HAND, host);
            player.getInventory().setChanged();
        }
    }

    private static boolean matches(ItemStack stack, UUID id) {
        return stack.getItem() instanceof JetpackItem && id.equals(JetpackItem.instanceId(JetpackItem.data(stack)));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Set<UUID> seen = new HashSet<>();
        ItemStack equipped = JetpackEquipment.get(player);
        if (!equipped.isEmpty() && hasFuelState(equipped)) tickHost(player, equipped, seen, true);
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) if (hasFuelState(stack)) tickHost(player, stack, seen, false);
        ItemStack offhand = player.getOffhandItem();
        if (hasFuelState(offhand)) tickHost(player, offhand, seen, false);
    }

    private static boolean hasFuelState(ItemStack stack) {
        if (!(stack.getItem() instanceof JetpackItem)) return false;
        CompoundTag tag = JetpackItem.data(stack);
        return tag.contains(FUEL_TAG) || tag.contains(BURN_LEFT);
    }

    private static void tickHost(ServerPlayer player, ItemStack host, Set<UUID> seen, boolean equipped) {
        CompoundTag tag = JetpackItem.data(host);
        UUID id = JetpackItem.instanceId(tag);
        if (id != null && !seen.add(id)) return;
        if (JetpackItem.energy(host) >= JetpackItem.CAPACITY) return;

        int left = tag.getIntOr(BURN_LEFT, 0);
        int total = tag.getIntOr(BURN_TOTAL, 0);
        if (left <= 0 || total <= 0 || left > total) {
            // Keep a stack of fuel in the jetpack's slot storage while the pack is
            // charged. One item is moved into the burn state only when the charge
            // has fallen to the 95% refill point.
            if (!mayConsumeNextFuel(JetpackItem.energy(host))) return;
            ItemStack fuel = getFuel(host, player.registryAccess());
            if (!isFuel(fuel)) return;
            int burnTicks = fuel.getBurnTime(RecipeType.SMELTING, player.level().fuelValues());
            if (burnTicks <= 0) return;
            fuel.shrink(1);
            writeFuel(tag, fuel, player.registryAccess());
            left = total = burnTicks;
        }

        // Derive credit from the real burn duration every tick. Never trust an
        // oversized cached BURN_VALUE on legacy item NBT: 1600 coal burn ticks = 300 FE.
        double budget = energyForBurnTicks(total);
        int consumedBurnTicks = Math.min(BURN_TICKS_PER_GAME_TICK, left);
        double fraction = accumulatedCreditForGameTick(total, left, tag.getDoubleOr(BURN_FRACTION, 0.0D));
        int whole = (int) fraction;
        if (whole > 0) {
            int received = JetpackItem.receive(host, whole, false);
            fraction -= received;
        }
        left -= consumedBurnTicks;
        tag.putInt(BURN_LEFT, left);
        tag.putInt(BURN_TOTAL, total);
        tag.putDouble(BURN_VALUE, budget);
        tag.putDouble(BURN_FRACTION, fraction);

        host.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        if (equipped) JetpackEquipment.save(player, host);
        else player.getInventory().setChanged();
    }

    private JetpackFueling() {}
}

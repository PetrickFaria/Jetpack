package br.com.petrickfaria.jetpack.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import java.util.UUID;
import br.com.petrickfaria.jetpack.network.JetpackNetwork;
import br.com.petrickfaria.jetpack.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.minecraft.core.component.DataComponentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import java.util.function.Supplier;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.minecraft.server.level.ServerPlayer;

/** Ten minutes per full charge, with fractional flight drain carried across ticks. */
public class JetpackItem extends Item {
    public static final int CAPACITY = 6000;
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, "jetpack");
    private static final Supplier<DataComponentType<Integer>> ENERGY = COMPONENTS.register("energy",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, CAPACITY))
                    .networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final int COAL_ENERGY = CAPACITY / 20;
    public static final String INSTANCE_ID = "JetpackInstance";
    private static final String FLIGHT_DRAIN_REMAINDER = "JetpackFlightDrainRemainder";
    private static final String FLIGHT_DRAIN_REMAINDER_V2 = "JetpackFlightDrainRemainderV2";
    private final int maximumHeight;
    private final String materialName;

    public JetpackItem(int maximumHeight, Properties properties, String materialName) {
        super(properties);
        this.maximumHeight = maximumHeight;
        this.materialName = materialName;
    }

    public int maximumHeight() { return maximumHeight; }
    public String materialName() { return materialName; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            ItemStack held = player.getItemInHand(hand);
            JetpackNetwork.openFuelMenu(serverPlayer, getOrCreateInstanceId(held), held);
        }
        return InteractionResult.SUCCESS;
    }

    public static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static UUID instanceId(CompoundTag tag) {
        return tag.read(INSTANCE_ID, UUIDUtil.CODEC).orElse(null);
    }

    public static UUID getOrCreateInstanceId(ItemStack stack) {
        UUID existing = instanceId(data(stack));
        if (existing != null) return existing;
        UUID id = UUID.randomUUID();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(INSTANCE_ID, UUIDUtil.CODEC, id));
        return id;
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        ModItems.ITEMS.getEntries().forEach(item -> event.registerItem(Capabilities.Energy.ITEM,
                (stack, access) -> new PackEnergy(access), item.get()));
    }

    public static int energy(ItemStack stack) {
        return stack.getItem() instanceof JetpackItem ? stack.getOrDefault(ENERGY.get(), storedEnergy(data(stack))) : 0;
    }

    private static int storedEnergy(CompoundTag tag) {
        return Math.clamp(tag.getIntOr("EnergyRedstonica", 0), 0, CAPACITY);
    }

    public static int receive(ItemStack stack, int amount, boolean simulate) {
        return transfer(stack, amount, simulate, true);
    }

    public static int consume(ItemStack stack, int amount, boolean simulate) {
        return transfer(stack, amount, simulate, false);
    }

    private static int transfer(ItemStack stack, int amount, boolean simulate, boolean insert) {
        if (!(stack.getItem() instanceof JetpackItem) || amount <= 0) return 0;
        var storage = new PackEnergy(ItemAccess.forStack(stack));
        try (var transaction = Transaction.openRoot()) {
            int moved = insert ? storage.insert(amount, transaction) : storage.extract(amount, transaction);
            if (!simulate) transaction.commit();
            return moved;
        }
    }

    /**
     * Pays one half of an FE for each powered tick while retaining whole-FE Forge Energy storage.
     * The small remainder is stored on the item, so flight duration is stable across pauses/reloads.
     */
    public static boolean consumeFlightTick(ItemStack stack) {
        if (!(stack.getItem() instanceof JetpackItem) || energy(stack) <= 0) return false;
        CompoundTag tag = data(stack);
        int remainder = tag.contains(FLIGHT_DRAIN_REMAINDER_V2)
                ? tag.getIntOr(FLIGHT_DRAIN_REMAINDER_V2, 0)
                : JetpackEnergyDrain.fromLegacyRemainder(tag.getIntOr(FLIGHT_DRAIN_REMAINDER, 0));
        JetpackEnergyDrain.Step step = JetpackEnergyDrain.nextStep(remainder);
        if (step.energyToConsume() > 0 && consume(stack, step.energyToConsume(), false) != step.energyToConsume())
            return false;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, updated -> {
            updated.putInt(FLIGHT_DRAIN_REMAINDER_V2, step.remainder());
            updated.remove(FLIGHT_DRAIN_REMAINDER);
        });
        return true;
    }

    private static final class PackEnergy extends ItemAccessEnergyHandler {
        private PackEnergy(ItemAccess access) {
            super(access, ENERGY.get(), CAPACITY, CAPACITY, CAPACITY);
        }

        @Override
        protected int getAmountFrom(ItemResource resource) {
            return resource.is(validItem)
                    ? resource.getOrDefault(ENERGY.get(), storedEnergy(
                            resource.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag())) : 0;
        }

    }
}

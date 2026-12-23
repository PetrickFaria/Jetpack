package br.com.petrickfaria.jetpack.network;

import br.com.petrickfaria.jetpack.JetpackMod;
import br.com.petrickfaria.jetpack.item.JetpackItem;
import br.com.petrickfaria.jetpack.player.JetpackEquipment;
import br.com.petrickfaria.jetpack.player.JetpackFlight;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import br.com.petrickfaria.jetpack.menu.JetpackFuelMenu;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;

public final class JetpackNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(FlightInput.TYPE, FlightInput.CODEC, FlightInput::handle);
        registrar.playToServer(EquipmentClick.TYPE, EquipmentClick.CODEC, EquipmentClick::handle);
        registrar.playToClient(EquipmentState.TYPE, EquipmentState.CODEC);
        registrar.playToClient(FlightState.TYPE, FlightState.CODEC);
        registrar.playToServer(ShiftClickEquip.TYPE, ShiftClickEquip.CODEC, ShiftClickEquip::handle);
        registrar.playToServer(OpenFuelFromInventory.TYPE, OpenFuelFromInventory.CODEC, OpenFuelFromInventory::handle);
        registrar.playToClient(ThrustSoundState.TYPE, ThrustSoundState.CODEC);
        registrar.playToServer(ShiftClickUnequip.TYPE, ShiftClickUnequip.CODEC, ShiftClickUnequip::handle);
        registrar.playToServer(OpenFuelFromEquipment.TYPE, OpenFuelFromEquipment.CODEC, OpenFuelFromEquipment::handle);
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(JetpackMod.MOD_ID, path));
    }

    public static void syncEquipment(ServerPlayer player) {
        EquipmentState message = new EquipmentState(player.getId(), JetpackEquipment.get(player));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, message);
    }
    public static void syncEquipmentSelf(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new EquipmentState(player.getId(), JetpackEquipment.get(player)));
    }
    public static void syncFlightState(ServerPlayer player, boolean active, double ceiling) {
        FlightState message = new FlightState(player.getId(), active, ceiling);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, message);
    }
    public static void syncThrustSound(ServerPlayer player, boolean playing) {
        ThrustSoundState message = new ThrustSoundState(player.getId(), playing);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, message);
    }

    @EventBusSubscriber(modid = JetpackMod.MOD_ID)
    public static final class Events {
        @SubscribeEvent public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                JetpackEquipment.restoreForgeEquipment(player);
                JetpackFlight.resetOnLogin(player);
                syncEquipment(player);
            }
        }
        @SubscribeEvent public static void onStartTracking(PlayerEvent.StartTracking event) {
            if (event.getEntity() instanceof ServerPlayer watcher && event.getTarget() instanceof ServerPlayer target) {
                PacketDistributor.sendToPlayer(watcher, new EquipmentState(target.getId(), JetpackEquipment.get(target)));
                var state = target.getPersistentData().getCompoundOrEmpty("jetpack_flight");
                var pack = JetpackEquipment.get(target);
                double ceiling = state.getDoubleOr("ceiling", 0.0D);
                if (!state.contains("ceiling") && pack.getItem() instanceof JetpackItem item)
                    ceiling = state.getDoubleOr("baseY", 0.0D) + item.maximumHeight();
                PacketDistributor.sendToPlayer(watcher, new FlightState(target.getId(), state.getBooleanOr("active", false), ceiling));
                PacketDistributor.sendToPlayer(watcher, new ThrustSoundState(target.getId(), state.getBooleanOr("thrustSound", false)));
            }
        }
    }

    public static final class FlightInput implements CustomPacketPayload {
        public static final Type<FlightInput> TYPE = JetpackNetwork.type("flight_input");
        private static final StreamCodec<RegistryFriendlyByteBuf, FlightInput> CODEC =
                StreamCodec.ofMember(FlightInput::write, FlightInput::decode);
        @Override public Type<FlightInput> type() { return TYPE; }

        private final boolean toggle, up, down;
        private final float strafe, forward;
        public FlightInput(boolean toggle, boolean up, boolean down, float strafe, float forward) {
            this.toggle = toggle; this.up = up; this.down = down; this.strafe = strafe; this.forward = forward;
        }
        private void write(RegistryFriendlyByteBuf b) {
            b.writeBoolean(toggle); b.writeBoolean(up); b.writeBoolean(down); b.writeFloat(strafe); b.writeFloat(forward);
        }
        private static FlightInput decode(RegistryFriendlyByteBuf b) {
            return new FlightInput(b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readFloat(), b.readFloat());
        }
        private static void handle(FlightInput m, IPayloadContext context) {
            if (context.player() instanceof ServerPlayer player)
                JetpackFlight.handleInput(player, m.toggle, m.up, m.down, m.strafe, m.forward);
        }
    }

    public record EquipmentClick() implements CustomPacketPayload {
        public static final Type<EquipmentClick> TYPE = JetpackNetwork.type("equipment_click");
        private static final StreamCodec<RegistryFriendlyByteBuf, EquipmentClick> CODEC =
                StreamCodec.unit(new EquipmentClick());
        @Override public Type<EquipmentClick> type() { return TYPE; }

        private static void handle(EquipmentClick m, IPayloadContext context) {
            if (!(context.player() instanceof ServerPlayer p) || !(p.containerMenu instanceof InventoryMenu)) return;
            ItemStack cursor = p.containerMenu.getCarried();
            if (!cursor.isEmpty() && !(cursor.getItem() instanceof JetpackItem)) return;
            ItemStack equipped = JetpackEquipment.get(p);
            if (cursor.isEmpty() && equipped.isEmpty()) return;
            JetpackEquipment.set(p, cursor);
            p.containerMenu.setCarried(equipped);
            p.containerMenu.broadcastChanges();
        }
    }

    /** Moves a jetpack from a player inventory slot into the accessory slot, without replacing it. */
    public static final class ShiftClickEquip implements CustomPacketPayload {
        public static final Type<ShiftClickEquip> TYPE = JetpackNetwork.type("shift_click_equip");
        private static final StreamCodec<RegistryFriendlyByteBuf, ShiftClickEquip> CODEC =
                StreamCodec.ofMember(ShiftClickEquip::write, ShiftClickEquip::decode);
        @Override public Type<ShiftClickEquip> type() { return TYPE; }

        private final int menuSlot;
        public ShiftClickEquip(int menuSlot) { this.menuSlot = menuSlot; }
        private void write(RegistryFriendlyByteBuf b) { b.writeVarInt(menuSlot); }
        private static ShiftClickEquip decode(RegistryFriendlyByteBuf b) { return new ShiftClickEquip(b.readVarInt()); }
        private static void handle(ShiftClickEquip m, IPayloadContext context) {
            if (!(context.player() instanceof ServerPlayer p) || !(p.containerMenu instanceof InventoryMenu) || !isPlayerInventorySlot(m.menuSlot)) return;
            if (!JetpackEquipment.get(p).isEmpty()) return;
            ItemStack source = inventoryStack(p, m.menuSlot);
            if (!(source.getItem() instanceof JetpackItem)) return;
            ItemStack moved = source.split(1);
            JetpackEquipment.set(p, moved);
            p.getInventory().setChanged();
            p.containerMenu.broadcastChanges();
        }
    }

    /** Returns the equipped jetpack to the first free player inventory slot. */
    public static final class ShiftClickUnequip implements CustomPacketPayload {
        public static final Type<ShiftClickUnequip> TYPE = JetpackNetwork.type("shift_click_unequip");
        private static final StreamCodec<RegistryFriendlyByteBuf, ShiftClickUnequip> CODEC =
                StreamCodec.ofMember(ShiftClickUnequip::write, ShiftClickUnequip::decode);
        @Override public Type<ShiftClickUnequip> type() { return TYPE; }

        private void write(RegistryFriendlyByteBuf b) {}
        private static ShiftClickUnequip decode(RegistryFriendlyByteBuf b) { return new ShiftClickUnequip(); }
        private static void handle(ShiftClickUnequip m, IPayloadContext context) {
            if (!(context.player() instanceof ServerPlayer p) || !(p.containerMenu instanceof InventoryMenu)) return;
            ItemStack equipped = JetpackEquipment.get(p);
            if (!(equipped.getItem() instanceof JetpackItem)) return;
            for (int slot = 0; slot < p.getInventory().getNonEquipmentItems().size(); slot++) {
                if (p.getInventory().getItem(slot).isEmpty()) {
                    p.getInventory().setItem(slot, equipped.copy());
                    p.getInventory().setChanged();
                    JetpackEquipment.set(p, ItemStack.EMPTY);
                    p.containerMenu.broadcastChanges();
                    return;
                }
            }
            // A full inventory leaves the original stack and its NBT equipped.
        }
    }

    /** Opens a fuel menu for the exact jetpack clicked in the player's inventory. */
    public static final class OpenFuelFromInventory implements CustomPacketPayload {
        public static final Type<OpenFuelFromInventory> TYPE = JetpackNetwork.type("open_fuel_from_inventory");
        private static final StreamCodec<RegistryFriendlyByteBuf, OpenFuelFromInventory> CODEC =
                StreamCodec.ofMember(OpenFuelFromInventory::write, OpenFuelFromInventory::decode);
        @Override public Type<OpenFuelFromInventory> type() { return TYPE; }

        private final int menuSlot;
        public OpenFuelFromInventory(int menuSlot) { this.menuSlot = menuSlot; }
        private void write(RegistryFriendlyByteBuf b) { b.writeVarInt(menuSlot); }
        private static OpenFuelFromInventory decode(RegistryFriendlyByteBuf b) { return new OpenFuelFromInventory(b.readVarInt()); }
        private static void handle(OpenFuelFromInventory m, IPayloadContext context) {
            if (!(context.player() instanceof ServerPlayer p) || !(p.containerMenu instanceof InventoryMenu) || !isPlayerInventorySlot(m.menuSlot)) return;
            ItemStack pack = inventoryStack(p, m.menuSlot);
            if (!(pack.getItem() instanceof JetpackItem)) return;
            UUID id = JetpackItem.getOrCreateInstanceId(pack);
            p.getInventory().setChanged();
            openFuelMenu(p, id, pack);
        }
    }

    /** Opens the fuel interface for the exact stack stored in the accessory slot. */
    public static final class OpenFuelFromEquipment implements CustomPacketPayload {
        public static final Type<OpenFuelFromEquipment> TYPE = JetpackNetwork.type("open_fuel_from_equipment");
        private static final StreamCodec<RegistryFriendlyByteBuf, OpenFuelFromEquipment> CODEC =
                StreamCodec.ofMember(OpenFuelFromEquipment::write, OpenFuelFromEquipment::decode);
        @Override public Type<OpenFuelFromEquipment> type() { return TYPE; }

        private void write(RegistryFriendlyByteBuf b) {}
        private static OpenFuelFromEquipment decode(RegistryFriendlyByteBuf b) { return new OpenFuelFromEquipment(); }
        private static void handle(OpenFuelFromEquipment m, IPayloadContext context) {
            if (!(context.player() instanceof ServerPlayer p) || !(p.containerMenu instanceof InventoryMenu)) return;
            ItemStack pack = JetpackEquipment.get(p);
            if (!(pack.getItem() instanceof JetpackItem)) return;
            UUID id = JetpackItem.getOrCreateInstanceId(pack);
            JetpackEquipment.set(p, pack); // Persist the ID on the equipped item before opening its menu.
            openFuelMenu(p, id, pack);
        }
    }

    public static void openFuelMenu(ServerPlayer player, UUID id, ItemStack pack) {
        ItemStack snapshot = pack.copy();
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, user) -> new JetpackFuelMenu(containerId, inventory, id),
                Component.literal("Abastecer Jetpack")), buf -> { buf.writeUUID(id); ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, snapshot); });
    }

    private static boolean isPlayerInventorySlot(int menuSlot) { return menuSlot >= 9 && menuSlot <= 44; }
    private static ItemStack inventoryStack(ServerPlayer player, int menuSlot) {
        int inventoryIndex = menuSlot <= 35 ? menuSlot : menuSlot - 36;
        return player.getInventory().getItem(inventoryIndex);
    }

    public record EquipmentState(int entityId, ItemStack stack) implements CustomPacketPayload {
        public static final Type<EquipmentState> TYPE = JetpackNetwork.type("equipment_state");
        private static final StreamCodec<RegistryFriendlyByteBuf, EquipmentState> CODEC =
                StreamCodec.ofMember(EquipmentState::write, EquipmentState::decode);
        @Override public Type<EquipmentState> type() { return TYPE; }

        public EquipmentState { stack = stack.copy(); }
        private void write(RegistryFriendlyByteBuf b) { b.writeVarInt(entityId); ItemStack.OPTIONAL_STREAM_CODEC.encode(b, stack); }
        private static EquipmentState decode(RegistryFriendlyByteBuf b) { return new EquipmentState(b.readVarInt(), ItemStack.OPTIONAL_STREAM_CODEC.decode(b)); }

    }

    public record FlightState(int entityId, boolean active, double ceiling) implements CustomPacketPayload {
        public static final Type<FlightState> TYPE = JetpackNetwork.type("flight_state");
        private static final StreamCodec<RegistryFriendlyByteBuf, FlightState> CODEC =
                StreamCodec.ofMember(FlightState::write, FlightState::decode);
        @Override public Type<FlightState> type() { return TYPE; }

        private void write(RegistryFriendlyByteBuf b) { b.writeVarInt(entityId); b.writeBoolean(active); b.writeDouble(ceiling); }
        private static FlightState decode(RegistryFriendlyByteBuf b) { return new FlightState(b.readVarInt(), b.readBoolean(), b.readDouble()); }

    }

    public record ThrustSoundState(int entityId, boolean playing) implements CustomPacketPayload {
        public static final Type<ThrustSoundState> TYPE = JetpackNetwork.type("thrust_sound_state");
        private static final StreamCodec<RegistryFriendlyByteBuf, ThrustSoundState> CODEC =
                StreamCodec.ofMember(ThrustSoundState::write, ThrustSoundState::decode);
        @Override public Type<ThrustSoundState> type() { return TYPE; }

        private void write(RegistryFriendlyByteBuf b) { b.writeVarInt(entityId); b.writeBoolean(playing); }
        private static ThrustSoundState decode(RegistryFriendlyByteBuf b) { return new ThrustSoundState(b.readVarInt(), b.readBoolean()); }

    }
    private JetpackNetwork() {}
}

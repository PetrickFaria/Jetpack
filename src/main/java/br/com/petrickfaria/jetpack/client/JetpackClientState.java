package br.com.petrickfaria.jetpack.client;

import net.minecraft.client.Minecraft;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import br.com.petrickfaria.jetpack.network.JetpackNetwork;

/** Client-side snapshots received from the server for the local player and tracked players. */
@net.neoforged.fml.common.EventBusSubscriber(modid = "jetpack", value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class JetpackClientState {
    @net.neoforged.bus.api.SubscribeEvent
    public static void registerPayloads(net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent event) {
        event.register(JetpackNetwork.EquipmentState.TYPE, (payload, context) -> setEquipment(payload.entityId(), payload.stack()));
        event.register(JetpackNetwork.FlightState.TYPE, (payload, context) -> setFlight(payload.entityId(), payload.active(), payload.ceiling()));
        event.register(JetpackNetwork.ThrustSoundState.TYPE, (payload, context) -> JetpackClientSounds.setThrust(payload.entityId(), payload.playing()));
    }

    private static final Map<Integer, ItemStack> EQUIPMENT = new HashMap<>();
    private static final Map<Integer, FlightState> FLIGHT = new HashMap<>();

    public static void setEquipment(int entityId, ItemStack stack) {
        if (stack.isEmpty()) EQUIPMENT.remove(entityId);
        else EQUIPMENT.put(entityId, stack.copy());
    }
    public static ItemStack getEquipment(int entityId) {
        ItemStack stack = EQUIPMENT.get(entityId);
        return stack == null ? ItemStack.EMPTY : stack.copy();
    }
    public static void setFlight(int entityId, boolean active, double ceiling) {
        if (active) {
            FlightState previous = FLIGHT.getOrDefault(entityId, FlightState.OFF);
            Minecraft mc = Minecraft.getInstance();
            if (!previous.active() && mc.player != null && mc.player.getId() == entityId) {
                var motion = mc.player.getDeltaMovement();
                if (motion.y < 0.0D) mc.player.setDeltaMovement(motion.x, 0.0D, motion.z);
            }
            FLIGHT.put(entityId, new FlightState(true, ceiling));
        }
        else FLIGHT.remove(entityId);
    }
    public static FlightState getFlight(int entityId) { return FLIGHT.getOrDefault(entityId, FlightState.OFF); }
    public static void remove(int entityId) { EQUIPMENT.remove(entityId); FLIGHT.remove(entityId); }
    public static void clear() { EQUIPMENT.clear(); FLIGHT.clear(); }

    public record FlightState(boolean active, double ceiling) {
        private static final FlightState OFF = new FlightState(false, 0.0D);
    }
    private JetpackClientState() {}
}

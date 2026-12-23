package br.com.petrickfaria.jetpack.player;

import br.com.petrickfaria.jetpack.item.JetpackItem;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.SharedConstants;
import com.mojang.serialization.Dynamic;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import br.com.petrickfaria.jetpack.network.JetpackNetwork;

/** Persistent accessory storage independent of the vanilla chest armor slot. */
public final class JetpackEquipment {
    private static final String EQUIPMENT_KEY = "jetpack_equipment";
    public static ItemStack get(Player player) {
        CompoundTag data = player.getPersistentData();
        ItemStack stack = readStack(data, EQUIPMENT_KEY, player.registryAccess());
        return stack.getItem() instanceof JetpackItem ? stack : ItemStack.EMPTY;
    }
    public static void set(Player player, ItemStack stack) {
        store(player, stack);
        if (player instanceof ServerPlayer serverPlayer) JetpackNetwork.syncEquipment(serverPlayer);
    }
    private static void store(Player player, ItemStack stack) {
        CompoundTag data = player.getPersistentData();
        if (stack.isEmpty() || !(stack.getItem() instanceof JetpackItem)) data.remove(EQUIPMENT_KEY);
        else {
            ItemStack one = stack.copy(); one.setCount(1);
            writeStack(data, EQUIPMENT_KEY, one, player.registryAccess());
        }
    }
    public static void save(Player player, ItemStack stack) {
        if (stack.getItem() instanceof JetpackItem) {
            store(player, stack);
            if (player instanceof ServerPlayer serverPlayer && serverPlayer.tickCount % 4 == 0)
                JetpackNetwork.syncEquipmentSelf(serverPlayer);
        }
    }
    public static void restoreForgeEquipment(ServerPlayer player) {
        var data = player.getPersistentData();
        if (data.contains(EQUIPMENT_KEY) || data.getBooleanOr("jetpack_forge_imported", false)) return;

        // NeoForge reads NeoForgeData, while Forge 1.19.2 used ForgeData.
        var server = player.level().getServer();
        Path players = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        try {
            CompoundTag saved = new CompoundTag();
            if (server.isSingleplayerOwner(new NameAndId(player.getGameProfile()))) {
                Path level = server.getWorldPath(LevelResource.LEVEL_DATA_FILE);
                if (Files.isRegularFile(level)) {
                    saved = NbtIo.readCompressed(level, NbtAccounter.create(32 * 1024 * 1024))
                            .getCompoundOrEmpty("Data").getCompoundOrEmpty("Player");
                }
            }
            if (saved.isEmpty()) {
                Path file = players.resolve(player.getUUID() + ".dat");
                if (!Files.isRegularFile(file)) return;
                saved = NbtIo.readCompressed(file, NbtAccounter.create(32 * 1024 * 1024));
            }
            if (saved.contains("NeoForgeData")) return;
            CompoundTag legacy = saved.getCompoundOrEmpty("ForgeData");
            ItemStack equipped = readStack(legacy, EQUIPMENT_KEY, player.registryAccess());
            if (!equipped.isEmpty()) store(player, equipped);
            legacy.getCompound("jetpack_flight").ifPresent(flight -> data.put("jetpack_flight", flight));
            if (!legacy.isEmpty()) data.putBoolean("jetpack_forge_imported", true);
        } catch (IOException error) {
            LogUtils.getLogger().warn("Unable to read legacy Jetpack data for {}", player.getUUID(), error);
        }
    }

    static ItemStack readStack(CompoundTag data, String key, HolderLookup.Provider registries) {
        CompoundTag encoded = data.getCompoundOrEmpty(key);
        if (encoded.isEmpty()) return ItemStack.EMPTY;
        // Vanilla cannot discover item stacks inside the mod's private NBT.
        if (encoded.contains("Count")) {
            var upgraded = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, encoded),
                    3120, SharedConstants.getCurrentVersion().dataVersion().version());
            if (!(upgraded.getValue() instanceof CompoundTag fixed)) return ItemStack.EMPTY;
            encoded = fixed;
        }
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), encoded)
                .result().orElse(ItemStack.EMPTY);
    }

    static void writeStack(CompoundTag data, String key, ItemStack stack, HolderLookup.Provider registries) {
        data.store(key, ItemStack.CODEC, registries.createSerializationContext(NbtOps.INSTANCE), stack);
    }

    private JetpackEquipment() {}
}

package dev.godcraftisles.items;

import com.mojang.serialization.Codec;
import dev.godcraftisles.GodcraftIsles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** World-persistent Overworld chunk ownership for the first territory system. */
public final class GodcraftTerritories extends SavedData {
    private static final Codec<List<String>> ENTRIES_CODEC = Codec.STRING.listOf();

    public static final Codec<GodcraftTerritories> CODEC = ENTRIES_CODEC.xmap(
            GodcraftTerritories::new,
            GodcraftTerritories::serializeEntries
    );

    public static final SavedDataType<GodcraftTerritories> TYPE = new SavedDataType<>(
            GodcraftIsles.id("territories"),
            GodcraftTerritories::new,
            CODEC,
            null
    );

    public enum ClaimResult {
        CLAIMED,
        RELEASED,
        OWNED_BY_OTHER
    }

    private final Map<String, String> owners = new LinkedHashMap<>();

    private GodcraftTerritories() {
    }

    private GodcraftTerritories(List<String> entries) {
        for (String entry : entries) {
            int separator = entry.indexOf('|');
            if (separator <= 0 || separator == entry.length() - 1) continue;
            String chunkKey = entry.substring(0, separator);
            String ownerId = entry.substring(separator + 1);
            if (chunkKey.matches("-?\\d+,-?\\d+") && isValidOwner(ownerId)) {
                owners.put(chunkKey, ownerId);
            }
        }
    }

    public static GodcraftTerritories get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public ClaimResult toggleClaim(int chunkX, int chunkZ, String ownerId) {
        String key = chunkX + "," + chunkZ;
        if (ownerId == null || ownerId.isBlank()) return ClaimResult.OWNED_BY_OTHER;
        String currentOwner = owners.get(key);

        if (currentOwner == null) {
            owners.put(key, ownerId);
            setDirty();
            return ClaimResult.CLAIMED;
        }

        if (currentOwner.equals(ownerId)) {
            owners.remove(key);
            setDirty();
            return ClaimResult.RELEASED;
        }

        return ClaimResult.OWNED_BY_OTHER;
    }

    public String getOwner(int chunkX, int chunkZ) {
        return owners.get(chunkX + "," + chunkZ);
    }

    public int getClaimCount(UUID playerId) {
        String ownerId = playerId.toString();
        return (int) owners.values().stream().filter(ownerId::equals).count();
    }

    private List<String> serializeEntries() {
        List<String> entries = new ArrayList<>(owners.size());
        owners.forEach((chunk, owner) -> entries.add(chunk + "|" + owner));
        return entries;
    }

    private static boolean isValidOwner(String value) {
        if (value.startsWith("team:")) return value.length() > "team:".length();
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}

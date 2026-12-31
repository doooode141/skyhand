package dev.godcraftisles.items;

import com.mojang.serialization.Codec;
import dev.godcraftisles.GodcraftIsles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Base64;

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

    public enum DiplomaticStatus {
        NEUTRAL,
        ALLY,
        RIVAL
    }

    public enum DiplomacyResult {
        ALLY,
        RIVAL,
        NEUTRAL,
        SAME_FACTION,
        NOT_FACTION_TERRITORY
    }

    private final Map<String, String> owners = new LinkedHashMap<>();
    private final Map<String, DiplomaticStatus> diplomacy = new LinkedHashMap<>();

    private GodcraftTerritories() {
    }

    private GodcraftTerritories(List<String> entries) {
        for (String entry : entries) {
            if (entry.startsWith("diplomacy|")) {
                String[] parts = entry.split("\\|", 4);
                if (parts.length == 4) {
                    try {
                        String firstTeam = decodeTeam(parts[1]);
                        String secondTeam = decodeTeam(parts[2]);
                        DiplomaticStatus status = DiplomaticStatus.valueOf(parts[3]);
                        if (!firstTeam.isBlank() && !secondTeam.isBlank() && !firstTeam.equals(secondTeam)) {
                            diplomacy.put(pairKey(firstTeam, secondTeam), status);
                        }
                    } catch (IllegalArgumentException ignored) {
                        // Ignore invalid entries rather than preventing the world from loading.
                    }
                }
                continue;
            }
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

    public DiplomacyResult cycleDiplomacy(int chunkX, int chunkZ, String actingFaction) {
        String targetOwner = owners.get(chunkX + "," + chunkZ);
        if (targetOwner == null || !targetOwner.startsWith("team:")) {
            return DiplomacyResult.NOT_FACTION_TERRITORY;
        }

        String targetFaction = targetOwner.substring("team:".length());
        if (actingFaction == null || actingFaction.isBlank() || actingFaction.equals(targetFaction)) {
            return DiplomacyResult.SAME_FACTION;
        }

        String key = pairKey(actingFaction, targetFaction);
        DiplomaticStatus current = diplomacy.getOrDefault(key, DiplomaticStatus.NEUTRAL);
        DiplomaticStatus next = switch (current) {
            case NEUTRAL -> DiplomaticStatus.ALLY;
            case ALLY -> DiplomaticStatus.RIVAL;
            case RIVAL -> DiplomaticStatus.NEUTRAL;
        };
        diplomacy.put(key, next);
        setDirty();

        return switch (next) {
            case ALLY -> DiplomacyResult.ALLY;
            case RIVAL -> DiplomacyResult.RIVAL;
            case NEUTRAL -> DiplomacyResult.NEUTRAL;
        };
    }

    public DiplomaticStatus getDiplomaticStatus(String firstFaction, String secondFaction) {
        if (firstFaction == null || secondFaction == null || firstFaction.equals(secondFaction)) {
            return DiplomaticStatus.NEUTRAL;
        }
        return diplomacy.getOrDefault(pairKey(firstFaction, secondFaction), DiplomaticStatus.NEUTRAL);
    }

    private List<String> serializeEntries() {
        List<String> entries = new ArrayList<>(owners.size() + diplomacy.size());
        owners.forEach((chunk, owner) -> entries.add(chunk + "|" + owner));
        diplomacy.forEach((pair, status) -> {
            int separator = pair.indexOf((char) 1);
            if (separator > 0) {
                String firstTeam = pair.substring(0, separator);
                String secondTeam = pair.substring(separator + 1);
                entries.add("diplomacy|" + encodeTeam(firstTeam) + "|" + encodeTeam(secondTeam) + "|" + status.name());
            }
        });
        return entries;
    }

    private static String pairKey(String firstTeam, String secondTeam) {
        return firstTeam.compareTo(secondTeam) <= 0
                ? firstTeam + (char) 1 + secondTeam
                : secondTeam + (char) 1 + firstTeam;
    }

    private static String encodeTeam(String team) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(team.getBytes(StandardCharsets.UTF_8));
    }

    private static String decodeTeam(String encoded) {
        return new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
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

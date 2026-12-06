package dev.qtiers;

import java.util.UUID;
import java.util.function.Function;

/** The tier-list websites, where to look players up, and how to read each site's answer. */
public enum TierSource {
    MCTIERS("MCTiers", "MCT", 0xFF5555,
            uuid -> "https://mctiers.net/api/v2/profile/" + undashed(uuid),
            name -> "https://mctiers.net/api/v2/profile/by-name/" + name,
            TierParsers::tierList),
    PVPTIERS("PvPTiers", "PVP", 0xE0544E,
            uuid -> "https://pvptiers.com/api/profile/" + undashed(uuid),
            name -> "https://pvptiers.com/api/search_profile/" + name,
            TierParsers::tierList),
    SUBTIERS("SubTiers", "SUB", 0x7ED957,
            uuid -> "https://subtiers.net/api/v2/profile/" + undashed(uuid),
            name -> "https://subtiers.net/api/v2/profile/by-name/" + name,
            TierParsers::tierList),
    MCPVP("MCPVP", "MC", 0xFFB547,
            uuid -> "https://www.mcpvp.com/@" + undashed(uuid),
            name -> "https://www.mcpvp.com/@" + name,
            TierParsers::mcpvp),
    PVPHQ("PVPHQ", "HQ", 0xA78BFA,
            uuid -> "https://pvphq.com/api/v1/players/" + uuid,
            name -> "https://pvphq.com/api/v1/players/by-name/" + name,
            TierParsers::pvphq),
    TIERMC("TierMC", "TMC", 0x5EC8E5,
            uuid -> "https://tiermc.com/api/v2/profile/" + uuid,
            name -> "https://tiermc.com/api/v2/profile/by-name/" + name,
            TierParsers::tiermc),
    // Minemen Club pages only take names, so nametag lookups first turn the uuid into a name
    MINEMEN("Minemen", "MMT", 0x3DD6A0,
            null,
            name -> "https://minemen.club/player/" + name + "/practice/modern",
            TierParsers::minemen);

    public final String displayName;
    public final String shortName;
    public final int color;
    private final Function<UUID, String> uuidUrl;
    private final Function<String, String> nameUrl;
    final TierParsers.Parser parser;

    TierSource(String displayName, String shortName, int color,
               Function<UUID, String> uuidUrl, Function<String, String> nameUrl, TierParsers.Parser parser) {
        this.displayName = displayName;
        this.shortName = shortName;
        this.color = color;
        this.uuidUrl = uuidUrl;
        this.nameUrl = nameUrl;
        this.parser = parser;
    }

    /** True for sites that can only be looked up by player name. */
    public boolean nameOnly() {
        return uuidUrl == null;
    }

    public String urlFor(UUID uuid) {
        return uuidUrl.apply(uuid);
    }

    /** {@code playerName} must already be URL-encoded. */
    public String urlFor(String playerName) {
        return nameUrl.apply(playerName);
    }

    private static String undashed(UUID uuid) {
        return uuid.toString().replace("-", "");
    }
}

package net.succ.succsclaims.data;

import java.util.UUID;

/** One claimed chunk. */
public class ClaimedChunk {
    private UUID team;
    private boolean forceLoaded;
    private final long claimedAt;

    public ClaimedChunk(UUID team, boolean forceLoaded, long claimedAt) {
        this.team = team;
        this.forceLoaded = forceLoaded;
        this.claimedAt = claimedAt;
    }

    public UUID team() { return team; }
    public boolean isForceLoaded() { return forceLoaded; }
    public long claimedAt() { return claimedAt; }

    void setTeam(UUID team) { this.team = team; }
    void setForceLoaded(boolean forceLoaded) { this.forceLoaded = forceLoaded; }
}

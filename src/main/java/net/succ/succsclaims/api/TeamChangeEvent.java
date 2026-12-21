package net.succ.succsclaims.api;

import net.neoforged.bus.api.Event;

import java.util.UUID;

/**
 * Posted on the NeoForge game bus (server side) after a player moves to another team: creating
 * or joining a party, leaving or being kicked, or their party being disbanded. A player's personal
 * team id is their own UUID.
 */
public class TeamChangeEvent extends Event {
    private final UUID player;
    private final UUID oldTeam;
    private final UUID newTeam;

    public TeamChangeEvent(UUID player, UUID oldTeam, UUID newTeam) {
        this.player = player;
        this.oldTeam = oldTeam;
        this.newTeam = newTeam;
    }

    public UUID getPlayer() { return player; }
    public UUID getOldTeam() { return oldTeam; }
    public UUID getNewTeam() { return newTeam; }
}

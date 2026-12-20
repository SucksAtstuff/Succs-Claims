package net.succ.succsclaims.team;

import java.util.Locale;

/** How fake players (Create deployers, mining turtles...) are treated in a claim. */
public enum FakePlayerMode {
    ALLOW,
    DENY,
    /**
     * Treat the fake player like the player whose UUID it carries. Mods that give their fake
     * player the owner's UUID work for the owner's team; fake players with a random UUID are denied.
     */
    CHECK_OWNER;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}

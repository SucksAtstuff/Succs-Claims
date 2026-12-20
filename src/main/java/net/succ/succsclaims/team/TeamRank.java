package net.succ.succsclaims.team;

import java.util.Locale;

public enum TeamRank {
    MEMBER,
    /** Can invite, kick members, unclaim and forceload. */
    OFFICER,
    OWNER;

    public boolean isAtLeast(TeamRank other) {
        return ordinal() >= other.ordinal();
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}

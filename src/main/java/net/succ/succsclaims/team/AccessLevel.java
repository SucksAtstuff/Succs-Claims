package net.succ.succsclaims.team;

import java.util.Locale;

/** Who a claim permission applies to. Team members always have access. */
public enum AccessLevel {
    /** Everyone. */
    PUBLIC,
    /** Team members and players the team added as allies. */
    ALLIES,
    /** Team members only. */
    MEMBERS;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}

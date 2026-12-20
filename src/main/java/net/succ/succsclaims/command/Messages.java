package net.succ.succsclaims.command;

import net.minecraft.network.chat.Component;
import net.minecraft.commands.CommandSourceStack;

final class Messages {
    private Messages() {}

    static int ok(CommandSourceStack src, String message) {
        src.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    static int fail(CommandSourceStack src, String message) {
        src.sendFailure(Component.literal(message));
        return 0;
    }
}

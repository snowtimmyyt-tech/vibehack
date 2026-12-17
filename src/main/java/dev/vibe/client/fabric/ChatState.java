package dev.vibe.client.fabric;

import java.util.Locale;

final class ChatState {
    static int unread = 0;

    /** True if message contains name as a whole word, ignoring case. */
    static boolean mentions(String message, String name) {
        if (name == null || name.isEmpty()) return false;
        return java.util.regex.Pattern.compile("(?<![a-z0-9_])" + java.util.regex.Pattern.quote(name.toLowerCase(Locale.ROOT)) + "(?![a-z0-9_])")
                .matcher(message.toLowerCase(Locale.ROOT)).find();
    }
}

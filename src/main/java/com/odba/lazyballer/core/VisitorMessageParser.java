package com.odba.lazyballer.core;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VisitorMessageParser {

    private static final Pattern FORMATTING_CODE_PATTERN = Pattern.compile("§[0-9a-fk-orA-FK-OR]");
    private static final Pattern VISITOR_MESSAGE_PATTERN = Pattern.compile(
            "^(?:\\[SkyBlock\\] )?(?:\\[[^\\]\\n:]+\\] )?([A-Za-z0-9_]{1,16}) is visiting Your Island!$"
    );

    private VisitorMessageParser() {
    }

    public static String stripFormatting(String input) {
        if (input == null) {
            return "";
        }
        return FORMATTING_CODE_PATTERN.matcher(input).replaceAll("");
    }

    public static Optional<String> parseVisitor(String rawMessage) {
        if (rawMessage == null) {
            return Optional.empty();
        }

        String cleaned = stripFormatting(rawMessage).trim();
        if (cleaned.isEmpty() || cleaned.contains(":")) {
            return Optional.empty();
        }

        Matcher matcher = VISITOR_MESSAGE_PATTERN.matcher(cleaned);
        if (!matcher.matches()) {
            return Optional.empty();
        }

        return Optional.of(matcher.group(1));
    }
}

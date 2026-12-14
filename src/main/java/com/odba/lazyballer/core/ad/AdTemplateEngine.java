/*
 * Copyright (C) 2026 Odba
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.odba.lazyballer.core.ad;

import com.odba.lazyballer.config.LazyBallerConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AdTemplateEngine {

    private static final Pattern VISIT_PREFIX_PATTERN = Pattern.compile("(?i)^(/visit\\s+\\S+)\\s+(.+)$");

    public enum Status {
        READY,
        ON_COOLDOWN,
        NO_TEMPLATES
    }

    public record AdResult(Status status, String message, int remainingCooldownSeconds) {
    }

    private final LongSupplier clockMillis;
    private int nextIndex = 0;
    private long lastEmitMillis = -1L;
    private String lastRenderedMessage = null;

    public AdTemplateEngine() {
        this(System::currentTimeMillis);
    }

    public AdTemplateEngine(LongSupplier clockMillis) {
        this.clockMillis = clockMillis != null ? clockMillis : System::currentTimeMillis;
    }

    public AdResult nextAd(LazyBallerConfig config, String loggedInIgn) {
        if (config == null) {
            return new AdResult(Status.NO_TEMPLATES, "", 0);
        }

        List<String> validTemplates = new ArrayList<>();
        if (config.adTemplates != null) {
            for (String template : config.adTemplates) {
                if (template != null && !template.isBlank()) {
                    validTemplates.add(template);
                }
            }
        }
        if (validTemplates.isEmpty()) {
            return new AdResult(Status.NO_TEMPLATES, "", 0);
        }

        long now = clockMillis.getAsLong();
        long cooldownMs = Math.max(0, config.adCooldownSeconds) * 1000L;
        if (lastEmitMillis >= 0) {
            long elapsed = now - lastEmitMillis;
            if (elapsed < cooldownMs) {
                int remainingSeconds = (int) ((cooldownMs - elapsed + 999L) / 1000L);
                return new AdResult(Status.ON_COOLDOWN, "", remainingSeconds);
            }
        }

        int size = validTemplates.size();
        int startIdx = nextIndex % size;
        int chosenIdx = startIdx;
        String chosen = formatTemplate(validTemplates.get(chosenIdx), config, loggedInIgn);

        if (size > 1 && lastRenderedMessage != null) {
            for (int offset = 0; offset < size; offset++) {
                int candidateIdx = (startIdx + offset) % size;
                String candidate = formatTemplate(validTemplates.get(candidateIdx), config, loggedInIgn);
                if (!candidate.equals(lastRenderedMessage)) {
                    chosenIdx = candidateIdx;
                    chosen = candidate;
                    break;
                }
            }
        }

        lastEmitMillis = now;
        lastRenderedMessage = chosen;
        nextIndex = (chosenIdx + 1) % size;
        return new AdResult(Status.READY, chosen, 0);
    }

    public static String formatTemplate(String template, LazyBallerConfig config, String loggedInIgn) {
        if (template == null) {
            return "";
        }

        String budget = config != null ? trimOrEmpty(config.adBudget) : "";
        String ignOverride = config != null ? trimOrEmpty(config.adIgnOverride) : "";
        String ign = !ignOverride.isEmpty() ? ignOverride : trimOrEmpty(loggedInIgn);
        String min = config != null ? nullToEmpty(config.adMin) : "";
        String max = config != null ? nullToEmpty(config.adMax) : "";
        String rules = config != null ? nullToEmpty(config.adRules) : "";

        String formatted = template
                .replace("{budget}", budget)
                .replace("{purse}", budget)
                .replace("{ign}", ign)
                .replace("{min}", min)
                .replace("{max}", max)
                .replace("{rules}", rules);
        return preventLeadingSlash(formatted);
    }

    public static String preventLeadingSlash(String message) {
        if (message == null) {
            return "";
        }
        String trimmed = message.trim();
        if (trimmed.startsWith("/")) {
            Matcher matcher = VISIT_PREFIX_PATTERN.matcher(trimmed);
            if (matcher.matches()) {
                trimmed = matcher.group(2).trim() + " | " + matcher.group(1).trim();
            }
            while (trimmed.startsWith("/")) {
                int idx = 0;
                while (idx < trimmed.length() && trimmed.charAt(idx) == '/') {
                    idx++;
                }
                trimmed = trimmed.substring(idx).trim();
            }
        }
        return trimmed;
    }

    public void reset() {
        nextIndex = 0;
        lastEmitMillis = -1L;
        lastRenderedMessage = null;
    }

    private static String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

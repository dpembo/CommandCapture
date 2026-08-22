package uk.co.pembo.commandcapture;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses human-friendly duration strings like {@code "5mins"}, {@code "5 mins"},
 * {@code "30s"}, {@code "1h"}, {@code "2 hours"} into a number of seconds.
 *
 * A bare number with no unit (e.g. {@code "30"}) is treated as seconds, so
 * existing numeric config values keep working.
 */
final class DurationParser {

    private static final Pattern PATTERN = Pattern.compile("^\\s*(\\d+)\\s*([a-zA-Z]*)\\s*$");

    private DurationParser() {
    }

    /**
     * @throws IllegalArgumentException if the string isn't a recognised duration
     */
    static long parseSeconds(String raw) {
        Matcher matcher = PATTERN.matcher(raw);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Not a valid duration: '" + raw + "'");
        }

        long amount = Long.parseLong(matcher.group(1));
        String unit = matcher.group(2).toLowerCase();

        long multiplier = switch (unit) {
            case "", "s", "sec", "secs", "second", "seconds" -> 1L;
            case "m", "min", "mins", "minute", "minutes" -> 60L;
            case "h", "hr", "hrs", "hour", "hours" -> 3600L;
            case "d", "day", "days" -> 86400L;
            default -> throw new IllegalArgumentException(
                    "Unrecognised duration unit '" + unit + "' in '" + raw + "'. "
                            + "Expected one of: s/sec/secs, m/min/mins, h/hr/hrs, d/day/days");
        };

        return amount * multiplier;
    }
}

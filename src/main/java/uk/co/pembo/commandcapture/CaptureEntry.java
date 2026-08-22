package uk.co.pembo.commandcapture;

import java.util.Objects;

/**
 * One configured {@code command -> json file} mapping, plus its own run
 * frequency (falls back to the plugin-wide default when unset).
 */
public final class CaptureEntry {

    private final String id;
    private final String command;
    private final String file;
    private final Long frequencySeconds; // null => use settings.default-frequency

    public CaptureEntry(String id, String command, String file, Long frequencySeconds) {
        this.id = Objects.requireNonNull(id, "id");
        this.command = Objects.requireNonNull(command, "command");
        this.file = Objects.requireNonNull(file, "file");
        this.frequencySeconds = frequencySeconds;
    }

    public String id() {
        return id;
    }

    public String command() {
        return command;
    }

    public String file() {
        return file;
    }

    /** Resolves against the given default when this entry didn't set its own. */
    public long frequencySeconds(long defaultSeconds) {
        return frequencySeconds == null ? defaultSeconds : frequencySeconds;
    }

    @Override
    public String toString() {
        return "CaptureEntry{id=%s, command=%s, file=%s, frequencySeconds=%s}"
                .formatted(id, command, file, frequencySeconds);
    }
}

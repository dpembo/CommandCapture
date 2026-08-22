package uk.co.pembo.commandcapture;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
// NOTE: compile against the real com.google.gson package - the shade plugin
// rewrites these references to uk.co.pembo.commandcapture.libs.gson at
// package time (see the <relocations> block in pom.xml). Don't import the
// relocated package here; it doesn't exist until after shading.

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.logging.Logger;

/**
 * Serialises a capture result to JSON and writes it out atomically: the
 * content is written to a sibling temp file first, then moved into place
 * with {@code ATOMIC_MOVE}, so nothing reading {@code file} ever observes a
 * half-written file. Permissions are set to 0644 afterwards where the
 * filesystem supports POSIX permissions.
 */
final class JsonOutputWriter {

    private final Gson prettyGson = new GsonBuilder().setPrettyPrinting().create();
    private final Gson compactGson = new GsonBuilder().create();
    private final Logger logger;

    JsonOutputWriter(Logger logger) {
        this.logger = logger;
    }

    void write(Path target, String id, String command, List<String> lines, boolean pretty) {
        CaptureResult result = new CaptureResult(id, command, Instant.now().toString(), lines);
        Gson gson = pretty ? prettyGson : compactGson;
        String json = gson.toJson(result);

        try {
            Path parent = target.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            Path tmp = Files.createTempFile(parent, target.getFileName().toString(), ".tmp");
            try {
                Files.writeString(tmp, json, StandardCharsets.UTF_8);
                applyPermissions(tmp);
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(tmp); // no-op if the move above already succeeded
            }
        } catch (IOException e) {
            logger.warning("[CommandCapture] Failed to write capture '%s' to %s: %s"
                    .formatted(id, target, e.getMessage()));
        }
    }

    private void applyPermissions(Path tmp) {
        try {
            Files.setPosixFilePermissions(tmp, EnumSet.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.GROUP_READ,
                    PosixFilePermission.OTHERS_READ
            ));
        } catch (UnsupportedOperationException | IOException ignored) {
            // Non-POSIX filesystem (e.g. Windows) - not worth failing the capture over.
        }
    }

    private record CaptureResult(String id, String command, String executedAt, List<String> lines) {
    }
}

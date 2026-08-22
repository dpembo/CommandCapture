package uk.co.pembo.commandcapture;

import org.bukkit.Bukkit;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class CommandCapturePlugin extends JavaPlugin {

    private final Map<String, CaptureEntry> captures = new LinkedHashMap<>();
    private final List<BukkitTask> scheduledTasks = new ArrayList<>();
    private JsonOutputWriter writer;

    private long defaultFrequencySeconds;
    private boolean runOnStartup;
    private boolean prettyPrint;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.writer = new JsonOutputWriter(getLogger());
        loadConfiguration();
        scheduleAll();
        if (runOnStartup) {
            captures.values().forEach(this::runCapture);
        }

        var command = getCommand("commandcapture");
        if (command != null) {
            CommandCaptureCommand executor = new CommandCaptureCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
    }

    @Override
    public void onDisable() {
        cancelAll();
    }

    /** Reloads config.yml from disk and re-applies scheduling. Safe to call repeatedly. */
    public void reload() {
        cancelAll();
        reloadConfig();
        loadConfiguration();
        scheduleAll();
        if (runOnStartup) {
            captures.values().forEach(this::runCapture);
        }
    }

    public Optional<CaptureEntry> findCapture(String id) {
        return Optional.ofNullable(captures.get(id));
    }

    public List<CaptureEntry> allCaptures() {
        return List.copyOf(captures.values());
    }

    /** Runs one capture immediately, off the calling thread's schedule. */
    public void runCapture(CaptureEntry entry) {
        // Command dispatch must happen on the main thread.
        Bukkit.getScheduler().runTask(this, () -> executeAndWrite(entry));
    }

    private void loadConfiguration() {
        captures.clear();

        ConfigurationSection settings = getConfig().getConfigurationSection("settings");

        String defaultFrequencyRaw = settings != null ? settings.getString("default-frequency", "60s") : "60s";
        defaultFrequencySeconds = parseFrequencyOrFallback(defaultFrequencyRaw, 60L, "settings.default-frequency");

        runOnStartup = settings == null || settings.getBoolean("run-on-startup", true);
        prettyPrint = settings == null || settings.getBoolean("pretty-print", true);

        List<Map<?, ?>> rawCaptures = getConfig().getMapList("captures");
        int autoId = 0;
        for (Map<?, ?> raw : rawCaptures) {
            Object commandObj = raw.get("command");
            Object fileObj = raw.get("file");
            if (commandObj == null || fileObj == null) {
                getLogger().warning("[CommandCapture] Skipping capture entry missing 'command' or 'file': " + raw);
                continue;
            }

            String id = raw.get("id") != null ? String.valueOf(raw.get("id")) : "capture-" + (++autoId);
            String command = String.valueOf(commandObj);
            String file = String.valueOf(fileObj);
            Long frequencySeconds = resolveFrequency(raw, id);

            if (captures.containsKey(id)) {
                getLogger().warning("[CommandCapture] Duplicate capture id '" + id + "', keeping the first one.");
                continue;
            }

            captures.put(id, new CaptureEntry(id, command, file, frequencySeconds));
        }

        getLogger().info("[CommandCapture] Loaded " + captures.size() + " capture(s).");
    }

    /**
     * Reads a capture's schedule from either the current {@code frequency}
     * key (a duration string like "5mins", "30s", "1h") or, for configs
     * written before that existed, the older {@code interval-seconds} key
     * (a plain number of seconds). Returns null to mean "use the plugin
     * default" when neither key is present.
     */
    private Long resolveFrequency(Map<?, ?> raw, String id) {
        Object frequencyObj = raw.get("frequency");
        if (frequencyObj != null) {
            try {
                return DurationParser.parseSeconds(String.valueOf(frequencyObj));
            } catch (IllegalArgumentException e) {
                getLogger().warning("[CommandCapture] Capture '" + id + "': " + e.getMessage()
                        + " - falling back to the default frequency.");
                return null;
            }
        }

        Object legacyIntervalObj = raw.get("interval-seconds");
        if (legacyIntervalObj instanceof Number number) {
            return number.longValue();
        }

        return null;
    }

    private long parseFrequencyOrFallback(String raw, long fallbackSeconds, String settingName) {
        try {
            return DurationParser.parseSeconds(raw);
        } catch (IllegalArgumentException e) {
            getLogger().warning("[CommandCapture] " + settingName + ": " + e.getMessage()
                    + " - falling back to " + fallbackSeconds + "s.");
            return fallbackSeconds;
        }
    }

    private void scheduleAll() {
        for (CaptureEntry entry : captures.values()) {
            long seconds = entry.frequencySeconds(defaultFrequencySeconds);
            if (seconds <= 0) {
                continue; // scheduling disabled; still runnable manually
            }
            long ticks = seconds * 20L;
            BukkitTask task = Bukkit.getScheduler().runTaskTimer(this,
                    () -> executeAndWrite(entry), ticks, ticks);
            scheduledTasks.add(task);
        }
    }

    private void cancelAll() {
        scheduledTasks.forEach(BukkitTask::cancel);
        scheduledTasks.clear();
    }

    private void executeAndWrite(CaptureEntry entry) {
        List<String> lines = new ArrayList<>();
        ConsoleCommandSender real = Bukkit.getConsoleSender();
        ConsoleCommandSender capturing = CapturingConsoleSender.wrap(real, lines);

        try {
            Bukkit.dispatchCommand(capturing, entry.command());
        } catch (Exception e) {
            getLogger().warning("[CommandCapture] Command '" + entry.command()
                    + "' (capture '" + entry.id() + "') threw an exception: " + e.getMessage());
            lines.add("[CommandCapture] exception running command: " + e);
        }

        Path target = resolvePath(entry.file());
        writer.write(target, entry.id(), entry.command(), lines, prettyPrint);
    }

    private Path resolvePath(String file) {
        Path path = Path.of(file);
        return path.isAbsolute() ? path : getDataFolder().toPath().resolve(path);
    }
}

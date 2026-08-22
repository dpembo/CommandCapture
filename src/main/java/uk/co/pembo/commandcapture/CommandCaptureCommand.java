package uk.co.pembo.commandcapture;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Collectors;

final class CommandCaptureCommand implements CommandExecutor, TabCompleter {

    private final CommandCapturePlugin plugin;

    CommandCaptureCommand(CommandCapturePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                              @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sender.sendMessage("Usage: /" + label + " <reload|list|run <id>>");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> {
                plugin.reload();
                sender.sendMessage("[CommandCapture] Configuration reloaded, " + plugin.allCaptures().size()
                        + " capture(s) active.");
            }
            case "list" -> {
                if (plugin.allCaptures().isEmpty()) {
                    sender.sendMessage("[CommandCapture] No captures configured.");
                } else {
                    sender.sendMessage("[CommandCapture] Configured captures:");
                    for (CaptureEntry entry : plugin.allCaptures()) {
                        sender.sendMessage(" - " + entry.id() + ": \"" + entry.command()
                                + "\" -> " + entry.file());
                    }
                }
            }
            case "run" -> {
                if (args.length < 2) {
                    sender.sendMessage("Usage: /" + label + " run <id>");
                    return true;
                }
                var entry = plugin.findCapture(args[1]);
                if (entry.isEmpty()) {
                    sender.sendMessage("[CommandCapture] No capture with id '" + args[1] + "'.");
                    return true;
                }
                plugin.runCapture(entry.get());
                sender.sendMessage("[CommandCapture] Ran '" + entry.get().id() + "' -> " + entry.get().file());
            }
            default -> sender.sendMessage("Usage: /" + label + " <reload|list|run <id>>");
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                 @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("reload", "list", "run").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("run")) {
            return plugin.allCaptures().stream()
                    .map(CaptureEntry::id)
                    .filter(id -> id.startsWith(args[1]))
                    .collect(Collectors.toList());
        }
        return List.of();
    }
}

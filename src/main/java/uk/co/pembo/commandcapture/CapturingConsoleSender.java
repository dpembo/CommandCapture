package uk.co.pembo.commandcapture;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.ConsoleCommandSender;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;

/**
 * Wraps the server's real {@link ConsoleCommandSender} in a dynamic proxy that
 * forwards every call through unchanged (so behaviour, permissions and normal
 * console logging are untouched) while also copying anything sent via one of
 * the {@code sendMessage(...)} overloads into a capture buffer.
 *
 * This is what lets us run a command "as console" and get its output back,
 * without needing a bespoke handler per command.
 */
final class CapturingConsoleSender {

    private CapturingConsoleSender() {
    }

    static ConsoleCommandSender wrap(ConsoleCommandSender real, List<String> captureInto) {
        InvocationHandler handler = (proxy, method, args) -> {
            if (args != null && method.getName().startsWith("sendMessage")) {
                for (Object arg : args) {
                    captureArg(arg, captureInto);
                }
            }
            try {
                return method.invoke(real, args);
            } catch (InvocationTargetException e) {
                throw e.getCause() != null ? e.getCause() : e;
            }
        };

        return (ConsoleCommandSender) Proxy.newProxyInstance(
                CapturingConsoleSender.class.getClassLoader(),
                new Class<?>[]{ConsoleCommandSender.class},
                handler
        );
    }

    private static void captureArg(Object arg, List<String> into) {
        switch (arg) {
            case null -> {
            }
            case String s -> into.add(s);
            case String[] arr -> into.addAll(List.of(arr));
            case Component component -> into.add(plainText(component));
            case ComponentLike componentLike -> into.add(plainText(componentLike.asComponent()));
            case Iterable<?> iterable -> {
                for (Object o : iterable) {
                    captureArg(o, into);
                }
            }
            default -> {
                // Anything else (e.g. the UUID in sendMessage(UUID, String)) is
                // irrelevant to the captured text and is simply ignored.
            }
        }
    }

    private static String plainText(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}

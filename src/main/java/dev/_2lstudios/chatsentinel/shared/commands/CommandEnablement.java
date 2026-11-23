package dev._2lstudios.chatsentinel.shared.commands;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Decides which plugin commands are enabled based on the {@code commands.<name>.enabled}
 * config paths. The lookup is supplied by the platform, so this class has no dependency
 * on Bukkit, BungeeCord or Velocity. Every command is enabled unless a config value
 * explicitly disables it, keeping existing configurations backwards compatible.
 */
public final class CommandEnablement {
    /** Every command and alias that can be gated through the configuration. */
    public static final List<String> KNOWN_COMMANDS = Collections.unmodifiableList(Arrays.asList(
            "chatsentinel", "mutechat", "autocorrect", "correction", "servermute",
            "muteall", "muteserver", "socialspy", "sspy"));

    private final BiFunction<String, Boolean, Boolean> lookup;
    private final Map<String, Boolean> cache = new HashMap<String, Boolean>();

    public CommandEnablement(final BiFunction<String, Boolean, Boolean> lookup) {
        this.lookup = lookup;
    }

    /** Returns whether the given command name is enabled. Unknown names default to enabled. */
    public boolean isEnabled(final String commandName) {
        final String name = normalize(commandName);
        if (cache.containsKey(name)) {
            return cache.get(name).booleanValue();
        }
        boolean enabled = true;
        try {
            final Boolean value = lookup.apply("commands." + name + ".enabled", Boolean.TRUE);
            enabled = value == null || value.booleanValue();
        } catch (RuntimeException ignored) {
            enabled = true;
        }
        cache.put(name, Boolean.valueOf(enabled));
        return enabled;
    }

    /** Returns only the enabled names, preserving their original spelling and order. */
    public List<String> filterEnabled(final String... names) {
        final List<String> result = new ArrayList<String>();
        for (String name : names) {
            if (isEnabled(name)) {
                result.add(name);
            }
        }
        return result;
    }

    /** Returns an instance where every command is enabled; used by legacy callers and tests. */
    public static CommandEnablement allEnabled() {
        return new CommandEnablement(new BiFunction<String, Boolean, Boolean>() {
            @Override
            public Boolean apply(final String path, final Boolean defaultValue) {
                return defaultValue;
            }
        });
    }

    private static String normalize(final String commandName) {
        if (commandName == null) {
            return "";
        }
        String result = commandName.trim().toLowerCase(Locale.ROOT);
        if (result.startsWith("/")) {
            result = result.substring(1);
        }
        return result;
    }
}

package me.rexsystems.rexBosses.util;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.configuration.ConfigurationSection;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Messages from the {@code messages} section of config.yml. Values that players can influence (names, chat input)
 * are escaped, so nobody can inject formatting through their name.
 */
public final class MessageService {

    /**
     * Placeholders whose values come from the config (boss names, status lines) and may hold formatting. Every
     * other placeholder is escaped.
     */
    private static final java.util.Set<String> RAW = java.util.Set.of("name", "boss_name", "phase_name", "status",
            "lines", "rewards", "metric", "top_lines", "next", "last_top");

    private final Map<String, List<String>> messages = new HashMap<>();
    private String prefix = "";

    public void load(ConfigurationSection section) {
        messages.clear();
        if (section == null) {
            return;
        }
        prefix = section.getString("prefix", "");
        for (String key : section.getKeys(true)) {
            if (section.isConfigurationSection(key)) {
                continue;
            }
            if (section.isList(key)) {
                messages.put(key, List.copyOf(section.getStringList(key)));
            } else {
                messages.put(key, List.of(section.getString(key, "")));
            }
        }
    }

    public static Map<String, String> vars(String... pairs) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1] == null ? "" : pairs[i + 1]);
        }
        return map;
    }

    public String raw(String key) {
        List<String> lines = messages.get(key);
        return lines == null || lines.isEmpty() ? "" : String.join("\n", lines);
    }

    public List<String> rawList(String key) {
        List<String> lines = messages.get(key);
        return lines == null ? List.of() : lines;
    }

    public boolean has(String key) {
        List<String> lines = messages.get(key);
        return lines != null && !(lines.size() == 1 && lines.get(0).isEmpty());
    }

    /**
     * Formatted message with the prefix in front of {@code <prefix>} if the text uses it, or of the first line.
     */
    public Component component(String key, Map<String, String> vars) {
        List<String> lines = messages.get(key);
        if (lines == null || lines.isEmpty()) {
            return Component.empty();
        }
        List<Component> parts = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.contains("{prefix}")) {
                line = line.replace("{prefix}", prefix);
            } else if (i == 0 && !line.startsWith("<noprefix>")) {
                line = prefix + line;
            }
            line = line.replace("<noprefix>", "");
            parts.add(TextParser.parse(fill(line, vars)));
        }
        return Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), parts);
    }

    public void send(Audience audience, String key, Map<String, String> vars) {
        if (audience == null || !has(key)) {
            return;
        }
        audience.sendMessage(component(key, vars));
    }

    public void send(Audience audience, String key, String... pairs) {
        send(audience, key, vars(pairs));
    }

    /**
     * Text without the prefix, for item names, boss bars and titles.
     */
    public Component plain(String key, Map<String, String> vars) {
        return TextParser.parse(fill(raw(key).replace("<noprefix>", ""), vars));
    }

    public static Component format(String text, Map<String, String> vars) {
        return TextParser.parse(fill(text, vars));
    }

    /**
     * Fills placeholders: config values as they are, everything else escaped.
     */
    public static String fill(String text, Map<String, String> vars) {
        if (text == null) {
            return "";
        }
        if (vars == null || vars.isEmpty()) {
            return text;
        }
        Map<String, String> raw = new HashMap<>();
        Map<String, String> escaped = new HashMap<>();
        for (Map.Entry<String, String> entry : vars.entrySet()) {
            if (RAW.contains(entry.getKey())) {
                raw.put(entry.getKey(), entry.getValue());
            } else {
                escaped.put(entry.getKey(), entry.getValue());
            }
        }
        return TextParser.apply(TextParser.applyRaw(text, raw), escaped);
    }

    public static Title title(String title, String subtitle, Map<String, String> vars, int fadeIn, int stay, int fadeOut) {
        return Title.title(format(title == null ? "" : title, vars), format(subtitle == null ? "" : subtitle, vars),
                Title.Times.times(Duration.ofMillis(fadeIn * 50L), Duration.ofMillis(stay * 50L), Duration.ofMillis(fadeOut * 50L)));
    }
}

package me.rexsystems.rexBosses.util;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;

import java.util.Locale;

/**
 * Sounds and particles read from the config. Bad names turn into "nothing", never into errors in the middle of a
 * fight.
 */
public final class Effects {

    private Effects() {
    }

    public record SoundSpec(Sound sound) {

        public static final SoundSpec NONE = new SoundSpec(null);

        /**
         * Reads {@code entity.wither.spawn}, optionally followed by volume and pitch: {@code entity.wither.spawn 2 0.8}.
         */
        public static SoundSpec parse(String raw, float defaultVolume, float defaultPitch) {
            if (raw == null || raw.isBlank() || raw.equalsIgnoreCase("none")) {
                return NONE;
            }
            String[] parts = raw.trim().split("\\s+");
            String name = parts[0].toLowerCase(Locale.ROOT);
            float volume = parts.length > 1 ? (float) Numbers.parseDouble(parts[1], defaultVolume) : defaultVolume;
            float pitch = parts.length > 2 ? (float) Numbers.parseDouble(parts[2], defaultPitch) : defaultPitch;
            try {
                return new SoundSpec(Sound.sound(Key.key(name), Sound.Source.HOSTILE, volume, pitch));
            } catch (Exception failure) {
                return NONE;
            }
        }

        public void play(Location location) {
            if (sound == null || location == null || location.getWorld() == null) {
                return;
            }
            location.getWorld().playSound(sound, location.getX(), location.getY(), location.getZ());
        }

        public void play(net.kyori.adventure.audience.Audience audience) {
            if (sound != null && audience != null) {
                audience.playSound(sound);
            }
        }
    }

    public record ParticleSpec(Particle particle, boolean dust, Color color, float size, int count, double spread,
                               double speed) {

        public static final ParticleSpec NONE = new ParticleSpec(null, false, null, 1F, 0, 0, 0);

        public static ParticleSpec parse(String name, String color, float size, int count, double spread, double speed) {
            if (name == null || name.isBlank() || name.equalsIgnoreCase("none")) {
                return NONE;
            }
            Particle particle = Registries.particle(name);
            if (particle == null) {
                return NONE;
            }
            boolean dust = Registries.particleName(name).equals("DUST");
            return new ParticleSpec(particle, dust, parseColor(color, Color.RED), size, count, spread, speed);
        }

        public static ParticleSpec read(ConfigurationSection section, String path, String fallback) {
            if (section == null) {
                return parse(fallback, null, 1.2F, 12, 0.3, 0.02);
            }
            if (section.isConfigurationSection(path)) {
                ConfigurationSection sub = section.getConfigurationSection(path);
                return parse(sub.getString("type", fallback), sub.getString("color"),
                        (float) sub.getDouble("size", 1.2), sub.getInt("count", 12),
                        sub.getDouble("spread", 0.3), sub.getDouble("speed", 0.02));
            }
            return parse(section.getString(path, fallback), section.getString(path + "-color"),
                    1.2F, 12, 0.3, 0.02);
        }

        public boolean present() {
            return particle != null;
        }

        public void spawn(Location location) {
            spawn(location, count, spread);
        }

        public void spawn(Location location, int amount, double offset) {
            if (particle == null || location == null) {
                return;
            }
            World world = location.getWorld();
            if (world == null) {
                return;
            }
            try {
                if (dust) {
                    world.spawnParticle(particle, location, Math.max(1, amount), offset, offset, offset, speed,
                            new Particle.DustOptions(color == null ? Color.RED : color, size));
                } else {
                    world.spawnParticle(particle, location, Math.max(1, amount), offset, offset, offset, speed);
                }
            } catch (RuntimeException ignored) {
                // Particle needs data we can't guess; skip it.
            }
        }

        /**
         * Flat ring on the ground, used to show where an attack will land.
         */
        public void ring(Location center, double radius) {
            if (particle == null || center == null) {
                return;
            }
            int points = (int) Math.max(12, Math.min(96, radius * 10));
            for (int i = 0; i < points; i++) {
                double angle = 2 * Math.PI * i / points;
                Location point = center.clone().add(Math.cos(angle) * radius, 0.15, Math.sin(angle) * radius);
                spawn(point, 1, 0);
            }
        }

        public void line(Location from, Location to, double step) {
            if (particle == null || from == null || to == null || from.getWorld() != to.getWorld()) {
                return;
            }
            Vector direction = to.toVector().subtract(from.toVector());
            double length = direction.length();
            if (length < 0.01) {
                return;
            }
            direction.normalize().multiply(step);
            Location point = from.clone();
            for (double travelled = 0; travelled <= length; travelled += step) {
                spawn(point, 1, 0);
                point.add(direction);
            }
        }
    }

    public static Color parseColor(String raw, Color fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String value = raw.trim();
        try {
            if (value.startsWith("#")) {
                return Color.fromRGB(Integer.parseInt(value.substring(1), 16));
            }
            String[] parts = value.split("\\s*,\\s*");
            if (parts.length == 3) {
                return Color.fromRGB(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
            }
        } catch (IllegalArgumentException failure) {
            return fallback;
        }
        return fallback;
    }
}

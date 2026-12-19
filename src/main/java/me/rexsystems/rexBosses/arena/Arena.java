package me.rexsystems.rexBosses.arena;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * A named place where bosses spawn and fight. Players outside the radius can't damage a boss tied to it, and the
 * boss is pulled back if it wanders out.
 */
public record Arena(String name, String world, double x, double y, double z, float yaw, float pitch, double radius) {

    public Location location() {
        World bukkitWorld = Bukkit.getWorld(world);
        if (bukkitWorld == null) {
            return null;
        }
        return new Location(bukkitWorld, x, y, z, yaw, pitch);
    }

    public boolean contains(Location location) {
        if (location == null || location.getWorld() == null || !location.getWorld().getName().equals(world)) {
            return false;
        }
        double dx = location.getX() - x;
        double dz = location.getZ() - z;
        return dx * dx + dz * dz <= radius * radius;
    }

    public Arena withRadius(double newRadius) {
        return new Arena(name, world, x, y, z, yaw, pitch, newRadius);
    }

    public static Arena at(String name, Location location, double radius) {
        return new Arena(name, location.getWorld().getName(), location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch(), radius);
    }
}

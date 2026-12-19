package me.rexsystems.rexBosses.storage;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Plain JDBC storage for kill stats, unclaimed reward items and the last kill of every boss. Works with SQLite (one
 * file, nothing to set up) and MySQL or MariaDB (for networks sharing stats). All methods block, so callers run them
 * on the storage thread.
 */
public final class SqlStorage implements AutoCloseable {

    public enum Dialect {
        SQLITE,
        MYSQL
    }

    public enum Metric {
        KILLS("kills"),
        DAMAGE("damage"),
        TOP("top_damage");

        private final String column;

        Metric(String column) {
            this.column = column;
        }

        public String column() {
            return column;
        }

        public static Metric parse(String input, Metric fallback) {
            if (input == null) {
                return fallback;
            }
            return switch (input.trim().toLowerCase(Locale.ROOT)) {
                case "kills", "kill" -> KILLS;
                case "damage", "dmg" -> DAMAGE;
                case "top", "mvp", "first", "top-damage", "top_damage" -> TOP;
                default -> fallback;
            };
        }
    }

    private final Dialect dialect;
    private final String url;
    private final String user;
    private final String password;
    private final String prefix;
    private final Logger logger;
    private Connection connection;

    public SqlStorage(Dialect dialect, String url, String user, String password, String tablePrefix, Logger logger) {
        this.dialect = dialect;
        this.url = url;
        this.user = user;
        this.password = password;
        this.prefix = tablePrefix == null || !tablePrefix.matches("[A-Za-z0-9_]*") ? "rexbosses_" : tablePrefix;
        this.logger = logger;
    }

    public static SqlStorage sqlite(String filePath, Logger logger) {
        return new SqlStorage(Dialect.SQLITE, "jdbc:sqlite:" + filePath, null, null, "rexbosses_", logger);
    }

    public static SqlStorage mysql(String host, int port, String database, String user, String password,
                                   boolean ssl, String tablePrefix, Logger logger) {
        String url = "jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useSSL=" + ssl + "&allowPublicKeyRetrieval=true&characterEncoding=utf8&autoReconnect=true";
        return new SqlStorage(Dialect.MYSQL, url, user, password, tablePrefix, logger);
    }

    public Dialect dialect() {
        return dialect;
    }

    public synchronized void init() throws SQLException {
        loadDriver();
        Connection conn = connection();
        try (Statement statement = conn.createStatement()) {
            String text = dialect == Dialect.MYSQL ? "VARCHAR(64)" : "TEXT";
            String auto = dialect == Dialect.MYSQL ? "BIGINT PRIMARY KEY AUTO_INCREMENT" : "INTEGER PRIMARY KEY AUTOINCREMENT";
            String blob = dialect == Dialect.MYSQL ? "MEDIUMBLOB" : "BLOB";
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS " + prefix + "stats ("
                    + "uuid CHAR(36) NOT NULL, boss " + text + " NOT NULL, name VARCHAR(16), "
                    + "kills BIGINT NOT NULL DEFAULT 0, damage DOUBLE NOT NULL DEFAULT 0, "
                    + "top_damage BIGINT NOT NULL DEFAULT 0, last_kill BIGINT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (uuid, boss))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS " + prefix + "pending ("
                    + "id " + auto + ", uuid CHAR(36) NOT NULL, boss " + text + " NOT NULL, "
                    + "item " + blob + " NOT NULL, created BIGINT NOT NULL)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS " + prefix + "last_kills ("
                    + "boss " + (dialect == Dialect.MYSQL ? "VARCHAR(64)" : "TEXT") + " NOT NULL PRIMARY KEY, "
                    + "killed_at BIGINT NOT NULL, killer VARCHAR(16), top_name VARCHAR(16), "
                    + "top_damage DOUBLE NOT NULL DEFAULT 0, duration_ms BIGINT NOT NULL DEFAULT 0)");
            if (dialect == Dialect.SQLITE) {
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS " + prefix + "pending_uuid ON " + prefix + "pending (uuid)");
            } else {
                try {
                    statement.executeUpdate("CREATE INDEX " + prefix + "pending_uuid ON " + prefix + "pending (uuid)");
                } catch (SQLException ignored) {
                    // Index already there.
                }
            }
        }
    }

    private void loadDriver() {
        String driver = dialect == Dialect.MYSQL ? "com.mysql.cj.jdbc.Driver" : "org.sqlite.JDBC";
        try {
            Class.forName(driver);
        } catch (ClassNotFoundException failure) {
            if (dialect == Dialect.MYSQL) {
                try {
                    Class.forName("org.mariadb.jdbc.Driver");
                } catch (ClassNotFoundException ignored) {
                    logger.warning("No MySQL driver found on the server.");
                }
            }
        }
    }

    private Connection connection() throws SQLException {
        if (connection != null) {
            boolean ok;
            try {
                ok = !connection.isClosed() && (dialect == Dialect.SQLITE || connection.isValid(2));
            } catch (SQLException failure) {
                ok = false;
            }
            if (ok) {
                return connection;
            }
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
        }
        connection = user == null ? DriverManager.getConnection(url) : DriverManager.getConnection(url, user, password);
        if (dialect == Dialect.SQLITE) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode=WAL");
                statement.execute("PRAGMA synchronous=NORMAL");
                statement.execute("PRAGMA busy_timeout=5000");
            }
        }
        return connection;
    }

    /**
     * Adds one boss fight to a player's stats.
     *
     * @param killed whether the boss died in this fight (counts as a kill for every rewarded player)
     * @param top    whether the player was first in damage
     */
    public synchronized void recordFight(UUID player, String name, String boss, double damage, boolean killed,
                                         boolean top, long time) throws SQLException {
        String sql;
        if (dialect == Dialect.MYSQL) {
            sql = "INSERT INTO " + prefix + "stats (uuid, boss, name, kills, damage, top_damage, last_kill) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE name = VALUES(name), "
                    + "kills = kills + VALUES(kills), damage = damage + VALUES(damage), "
                    + "top_damage = top_damage + VALUES(top_damage), last_kill = GREATEST(last_kill, VALUES(last_kill))";
        } else {
            sql = "INSERT INTO " + prefix + "stats (uuid, boss, name, kills, damage, top_damage, last_kill) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT(uuid, boss) DO UPDATE SET name = excluded.name, "
                    + "kills = kills + excluded.kills, damage = damage + excluded.damage, "
                    + "top_damage = top_damage + excluded.top_damage, last_kill = MAX(last_kill, excluded.last_kill)";
        }
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, player.toString());
            statement.setString(2, boss);
            statement.setString(3, name);
            statement.setLong(4, killed ? 1L : 0L);
            statement.setDouble(5, Math.max(0D, damage));
            statement.setLong(6, top ? 1L : 0L);
            statement.setLong(7, killed ? time : 0L);
            statement.executeUpdate();
        }
    }

    public synchronized Map<String, BossStats> loadStats(UUID player) throws SQLException {
        Map<String, BossStats> result = new HashMap<>();
        try (PreparedStatement statement = connection().prepareStatement(
                "SELECT boss, kills, damage, top_damage, last_kill FROM " + prefix + "stats WHERE uuid = ?")) {
            statement.setString(1, player.toString());
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString(1), new BossStats(rs.getLong(2), rs.getDouble(3), rs.getLong(4), rs.getLong(5)));
                }
            }
        }
        return result;
    }

    /**
     * Leaderboard for one boss, or for all bosses added up when {@code boss} is null.
     */
    public synchronized List<TopEntry> top(String boss, Metric metric, int limit) throws SQLException {
        String column = metric.column();
        String sql;
        if (boss == null) {
            sql = "SELECT uuid, MAX(name), SUM(" + column + ") AS v FROM " + prefix + "stats GROUP BY uuid "
                    + "HAVING SUM(" + column + ") > 0 ORDER BY v DESC LIMIT ?";
        } else {
            sql = "SELECT uuid, name, " + column + " AS v FROM " + prefix + "stats WHERE boss = ? AND " + column
                    + " > 0 ORDER BY v DESC LIMIT ?";
        }
        List<TopEntry> result = new ArrayList<>();
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            int index = 1;
            if (boss != null) {
                statement.setString(index++, boss);
            }
            statement.setInt(index, Math.max(1, limit));
            try (ResultSet rs = statement.executeQuery()) {
                int position = 1;
                while (rs.next()) {
                    UUID id;
                    try {
                        id = UUID.fromString(rs.getString(1));
                    } catch (IllegalArgumentException failure) {
                        continue;
                    }
                    String name = rs.getString(2);
                    result.add(new TopEntry(position++, id, name == null ? "?" : name, rs.getDouble(3)));
                }
            }
        }
        return result;
    }

    public synchronized long addPending(UUID player, String boss, byte[] item, long time) throws SQLException {
        try (PreparedStatement statement = connection().prepareStatement(
                "INSERT INTO " + prefix + "pending (uuid, boss, item, created) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, player.toString());
            statement.setString(2, boss);
            statement.setBytes(3, item);
            statement.setLong(4, time);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : -1L;
            }
        }
    }

    public synchronized List<PendingItem> pending(UUID player) throws SQLException {
        List<PendingItem> result = new ArrayList<>();
        try (PreparedStatement statement = connection().prepareStatement(
                "SELECT id, boss, item, created FROM " + prefix + "pending WHERE uuid = ? ORDER BY id")) {
            statement.setString(1, player.toString());
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(new PendingItem(rs.getLong(1), rs.getString(2), rs.getBytes(3), rs.getLong(4)));
                }
            }
        }
        return result;
    }

    public synchronized int pendingCount(UUID player) throws SQLException {
        try (PreparedStatement statement = connection().prepareStatement(
                "SELECT COUNT(*) FROM " + prefix + "pending WHERE uuid = ?")) {
            statement.setString(1, player.toString());
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /**
     * Deletes a pending item for its owner. Returns false if it was already taken, so the same item can never be
     * claimed twice even with two clicks at once.
     */
    public synchronized boolean takePending(UUID player, long id) throws SQLException {
        try (PreparedStatement statement = connection().prepareStatement(
                "DELETE FROM " + prefix + "pending WHERE id = ? AND uuid = ?")) {
            statement.setLong(1, id);
            statement.setString(2, player.toString());
            return statement.executeUpdate() == 1;
        }
    }

    public synchronized void saveLastKill(String boss, LastKill kill) throws SQLException {
        String sql;
        if (dialect == Dialect.MYSQL) {
            sql = "REPLACE INTO " + prefix + "last_kills (boss, killed_at, killer, top_name, top_damage, duration_ms) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
        } else {
            sql = "INSERT OR REPLACE INTO " + prefix + "last_kills (boss, killed_at, killer, top_name, top_damage, duration_ms) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
        }
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, boss);
            statement.setLong(2, kill.time());
            statement.setString(3, kill.killer());
            statement.setString(4, kill.topName());
            statement.setDouble(5, kill.topDamage());
            statement.setLong(6, kill.durationMillis());
            statement.executeUpdate();
        }
    }

    public synchronized Map<String, LastKill> lastKills() throws SQLException {
        Map<String, LastKill> result = new HashMap<>();
        try (Statement statement = connection().createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT boss, killed_at, killer, top_name, top_damage, duration_ms FROM " + prefix + "last_kills")) {
            while (rs.next()) {
                result.put(rs.getString(1), new LastKill(rs.getLong(2), rs.getString(3), rs.getString(4),
                        rs.getDouble(5), rs.getLong(6)));
            }
        }
        return result;
    }

    /**
     * Removes all stats, or one player's stats, or one boss's stats.
     */
    public synchronized int resetStats(UUID player, String boss) throws SQLException {
        StringBuilder sql = new StringBuilder("DELETE FROM " + prefix + "stats");
        List<String> args = new ArrayList<>();
        if (player != null || boss != null) {
            sql.append(" WHERE ");
            if (player != null) {
                sql.append("uuid = ?");
                args.add(player.toString());
            }
            if (boss != null) {
                if (player != null) {
                    sql.append(" AND ");
                }
                sql.append("boss = ?");
                args.add(boss);
            }
        }
        try (PreparedStatement statement = connection().prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) {
                statement.setString(i + 1, args.get(i));
            }
            return statement.executeUpdate();
        }
    }

    @Override
    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException failure) {
                logger.log(Level.FINE, "Closing the database failed", failure);
            }
            connection = null;
        }
    }

    public record BossStats(long kills, double damage, long topDamage, long lastKill) {
        public static final BossStats EMPTY = new BossStats(0L, 0D, 0L, 0L);

        public BossStats plus(BossStats other) {
            return new BossStats(kills + other.kills, damage + other.damage, topDamage + other.topDamage,
                    Math.max(lastKill, other.lastKill));
        }
    }

    public record TopEntry(int position, UUID player, String name, double value) {
    }

    public record PendingItem(long id, String boss, byte[] item, long created) {
    }

    public record LastKill(long time, String killer, String topName, double topDamage, long durationMillis) {
    }
}

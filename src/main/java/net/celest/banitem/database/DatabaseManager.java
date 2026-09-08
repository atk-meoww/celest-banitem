package net.celest.banitem.database;

import org.bukkit.Material;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.*;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class DatabaseManager {

    private final JavaPlugin plugin;
    private Connection connection;
    private final String dbPath;

    public DatabaseManager(JavaPlugin plugin) {
        this.plugin = plugin;
        File dataFolder = plugin.getDataFolder();
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }
        this.dbPath = new File(dataFolder, "celestbanitem.db").getAbsolutePath();
        connect();
        createTables();
    }

    private synchronized void connect() {
        try {
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbPath);

            // Execute PRAGMAs with try-with-resources to ensure statements are closed cleanly
            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA busy_timeout = 5000;");
                stmt.execute("PRAGMA journal_mode = WAL;");
                stmt.execute("PRAGMA synchronous = NORMAL;");
            }

            plugin.getLogger().info("[Database] Connected to SQLite: celestbanitem.db");
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to connect to SQLite", e);
        }
    }

    private synchronized void checkConnection() {
        try {
            if (connection == null || connection.isClosed()) {
                connect();
            }
        } catch (SQLException e) {
            connect();
        }
    }

    private synchronized void createTables() {
        checkConnection();
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS banned_items (" +
                    "material TEXT PRIMARY KEY NOT NULL" +
                    ");");

            stmt.execute("CREATE TABLE IF NOT EXISTS player_data (" +
                    "uuid TEXT PRIMARY KEY NOT NULL, " +
                    "player_name TEXT DEFAULT '', " +
                    "warnings INTEGER DEFAULT 0, " +
                    "ban_expiry BIGINT DEFAULT 0, " +
                    "last_warning_time BIGINT DEFAULT 0" +
                    ");");

            plugin.getLogger().info("[Database] Tables initialized successfully.");
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to create tables", e);
        }
    }

    // ==================== BANNED ITEMS ====================

    public synchronized Set<Material> loadBannedItems() {
        checkConnection();
        Set<Material> items = ConcurrentHashMap.newKeySet();
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT material FROM banned_items")) {
            while (rs.next()) {
                Material mat = Material.matchMaterial(rs.getString("material"));
                if (mat != null) items.add(mat);
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to load banned items", e);
        }
        return items;
    }

    public synchronized boolean addBannedItem(Material material) {
        checkConnection();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO banned_items (material) VALUES (?)")) {
            ps.setString(1, material.name());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to add banned item", e);
            return false;
        }
    }

    public synchronized boolean removeBannedItem(Material material) {
        checkConnection();
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM banned_items WHERE material = ?")) {
            ps.setString(1, material.name());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to remove banned item", e);
            return false;
        }
    }

    public synchronized void migrateBannedItems(Set<Material> fromConfig) {
        if (fromConfig.isEmpty()) return;
        checkConnection();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO banned_items (material) VALUES (?)")) {
            for (Material mat : fromConfig) {
                ps.setString(1, mat.name());
                ps.addBatch();
            }
            ps.executeBatch();
            plugin.getLogger().info("[Database] Migrated " + fromConfig.size() + " banned items from config.yml to SQLite.");
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to migrate banned items", e);
        }
    }

    // ==================== PLAYER DATA ====================

    public synchronized int getWarnings(UUID uuid) {
        checkConnection();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT warnings FROM player_data WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("warnings");
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to get warnings", e);
        }
        return 0;
    }

    public synchronized int addWarning(UUID uuid, String playerName) {
        checkConnection();
        ensurePlayerExists(uuid, playerName);
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE player_data SET warnings = warnings + 1, last_warning_time = ?, player_name = ? WHERE uuid = ?")) {
            ps.setLong(1, System.currentTimeMillis());
            ps.setString(2, playerName);
            ps.setString(3, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to add warning", e);
        }
        return getWarnings(uuid);
    }

    public synchronized void resetWarnings(UUID uuid) {
        checkConnection();
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE player_data SET warnings = 0 WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to reset warnings", e);
        }
    }

    public synchronized void setBanExpiry(UUID uuid, long expiryMillis) {
        checkConnection();
        ensurePlayerExists(uuid, "");
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE player_data SET ban_expiry = ? WHERE uuid = ?")) {
            ps.setLong(1, expiryMillis);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to set ban expiry", e);
        }
    }

    public synchronized long getBanExpiry(UUID uuid) {
        checkConnection();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT ban_expiry FROM player_data WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("ban_expiry");
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to get ban expiry", e);
        }
        return 0L;
    }

    public synchronized void clearBanExpiry(UUID uuid) {
        setBanExpiry(uuid, 0L);
    }

    public synchronized void loadAllPlayerData(ConcurrentHashMap<UUID, long[]> cache) {
        checkConnection();
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT uuid, warnings, ban_expiry, last_warning_time FROM player_data")) {
            while (rs.next()) {
                UUID uuid = UUID.fromString(rs.getString("uuid"));
                long[] data = new long[]{
                        rs.getInt("warnings"),
                        rs.getLong("ban_expiry"),
                        rs.getLong("last_warning_time")
                };
                cache.put(uuid, data);
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to load player data", e);
        }
    }

    private void ensurePlayerExists(UUID uuid, String playerName) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO player_data (uuid, player_name, warnings, ban_expiry, last_warning_time) VALUES (?, ?, 0, 0, 0)")) {
            ps.setString(1, uuid.toString());
            ps.setString(2, playerName);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to ensure player exists", e);
        }
    }

    public synchronized void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
                plugin.getLogger().info("[Database] SQLite connection closed.");
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[Database] Failed to close connection", e);
        }
    }
}

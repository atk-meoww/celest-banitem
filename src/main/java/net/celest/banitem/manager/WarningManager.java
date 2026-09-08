package net.celest.banitem.manager;

import net.celest.banitem.config.ConfigManager;
import net.celest.banitem.database.DatabaseManager;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class WarningManager {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final DatabaseManager databaseManager;

    // Cache: [0]=warnings, [1]=banExpiry, [2]=lastWarningTime
    private final ConcurrentHashMap<UUID, long[]> cache = new ConcurrentHashMap<>();

    public WarningManager(JavaPlugin plugin, ConfigManager configManager, DatabaseManager databaseManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.databaseManager = databaseManager;
        loadData();
    }

    public void loadData() {
        cache.clear();
        databaseManager.loadAllPlayerData(cache);
        plugin.getLogger().info("Loaded " + cache.size() + " player warning records from SQLite.");
    }

    public void saveData() {
        databaseManager.close();
    }

    public int addWarning(UUID uuid, String playerName) {
        // Update DB async
        Bukkit.getAsyncScheduler().runNow(plugin, task ->
                databaseManager.addWarning(uuid, playerName));

        // Update cache immediately
        long[] data = cache.computeIfAbsent(uuid, k -> new long[]{0, 0, 0});
        data[0]++;
        data[2] = System.currentTimeMillis();
        return (int) data[0];
    }

    public int getWarnings(UUID uuid) {
        long[] data = cache.get(uuid);
        return data != null ? (int) data[0] : 0;
    }

    public void resetWarnings(UUID uuid) {
        long[] data = cache.computeIfAbsent(uuid, k -> new long[]{0, 0, 0});
        data[0] = 0;
        Bukkit.getAsyncScheduler().runNow(plugin, task ->
                databaseManager.resetWarnings(uuid));
    }

    public void setBanExpiry(UUID uuid, long expiryMillis) {
        long[] data = cache.computeIfAbsent(uuid, k -> new long[]{0, 0, 0});
        data[1] = expiryMillis;
        Bukkit.getAsyncScheduler().runNow(plugin, task ->
                databaseManager.setBanExpiry(uuid, expiryMillis));
    }

    public long getBanExpiry(UUID uuid) {
        long[] data = cache.get(uuid);
        return data != null ? data[1] : 0L;
    }

    public boolean isBanned(UUID uuid) {
        long[] data = cache.get(uuid);
        if (data == null) return false;
        if (data[1] <= 0) return false;
        if (data[1] > System.currentTimeMillis()) {
            return true;
        }
        // Expired — auto clear
        data[1] = 0L;
        Bukkit.getAsyncScheduler().runNow(plugin, task ->
                databaseManager.clearBanExpiry(uuid));
        return false;
    }

    public long getRemainingBanMinutes(UUID uuid) {
        long[] data = cache.get(uuid);
        if (data == null || data[1] <= 0) return 0;
        long remaining = data[1] - System.currentTimeMillis();
        if (remaining <= 0) return 0;
        return (remaining / 60000L) + 1;
    }

    public void clearBan(UUID uuid) {
        long[] data = cache.computeIfAbsent(uuid, k -> new long[]{0, 0, 0});
        data[1] = 0L;
        Bukkit.getAsyncScheduler().runNow(plugin, task ->
                databaseManager.clearBanExpiry(uuid));
    }
}

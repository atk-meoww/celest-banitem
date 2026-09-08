package net.celest.banitem.manager;

import net.celest.banitem.config.ConfigManager;
import net.celest.banitem.database.DatabaseManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Recipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class BanListManager {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final DatabaseManager databaseManager;
    private final Set<Material> bannedItems = ConcurrentHashMap.newKeySet();

    public BanListManager(JavaPlugin plugin, ConfigManager configManager, DatabaseManager databaseManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.databaseManager = databaseManager;
        loadFromConfig();
    }

    private void loadFromConfig() {
        Set<Material> fromConfig = configManager.getBannedItems();
        bannedItems.clear();
        bannedItems.addAll(fromConfig);
        plugin.getLogger().info("Loaded " + bannedItems.size() + " banned items from config.yml.");
    }

    public void removeRecipes() {
        int removed = 0;
        Iterator<Recipe> iterator = Bukkit.recipeIterator();
        while (iterator.hasNext()) {
            Recipe recipe = iterator.next();
            if (recipe.getResult() != null && isBanned(recipe.getResult().getType())) {
                iterator.remove();
                removed++;
            }
        }
        if (removed > 0) {
            plugin.getLogger().info("Removed " + removed + " recipes for banned items.");
        }
    }

    public boolean addBannedItem(Material material) {
        if (bannedItems.contains(material)) return false;
        bannedItems.add(material);
        configManager.addBannedItem(material);
        removeRecipes();
        return true;
    }

    public boolean removeBannedItem(Material material) {
        if (!bannedItems.contains(material)) return false;
        bannedItems.remove(material);
        configManager.removeBannedItem(material);
        plugin.getLogger().info("Removed " + material.name() + " from ban list. Note: removed recipes won't restore until server restart.");
        return true;
    }

    public boolean isBanned(Material material) {
        return material != null && bannedItems.contains(material);
    }

    public Set<Material> getBannedItems() {
        return Collections.unmodifiableSet(bannedItems);
    }

    public void reload() {
        configManager.reload();
        loadFromConfig();
        removeRecipes();
    }
}

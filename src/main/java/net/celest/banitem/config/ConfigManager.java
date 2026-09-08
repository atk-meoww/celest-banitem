package net.celest.banitem.config;

import net.celest.banitem.CelestBanItem;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages loading, saving, and type-safe access to configuration values
 * and messages for CelestBanItem.
 */
public class ConfigManager {

    private final JavaPlugin plugin;
    private FileConfiguration config;
    private final Set<Material> bannedItems = ConcurrentHashMap.newKeySet();

    private int maxWarnings;
    private int banDurationMinutes;
    private boolean resetWarningsAfterBan;
    private boolean confiscateOnJoin;
    private String banMethod;
    private String banCommand;

    private boolean webhookEnabled;
    private String webhookUrl;
    private String webhookBotName;
    private String webhookAvatarUrl;
    private boolean webhookNotifyWarning;
    private boolean webhookNotifyBan;
    private boolean webhookNotifyConfiscated;
    private boolean webhookNotifyAdmin;

    private final Map<String, String> messages = new ConcurrentHashMap<>();

    /**
     * Constructs a ConfigManager with a CelestBanItem instance.
     *
     * @param plugin the CelestBanItem plugin instance
     */
    public ConfigManager(CelestBanItem plugin) {
        this((JavaPlugin) plugin);
    }

    /**
     * Constructs a ConfigManager with a JavaPlugin instance.
     *
     * @param plugin the JavaPlugin instance
     */
    public ConfigManager(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "Plugin instance cannot be null");
        this.plugin.saveDefaultConfig();
        reload();
    }

    /**
     * Reloads configuration from disk and updates all cached values.
     */
    public synchronized void reload() {
        this.plugin.reloadConfig();
        this.config = this.plugin.getConfig();

        // Load banned items list
        this.bannedItems.clear();
        List<String> rawBannedItems = this.config.getStringList("banned-items");
        for (String itemName : rawBannedItems) {
            if (itemName == null || itemName.trim().isEmpty()) {
                continue;
            }
            Material material = Material.matchMaterial(itemName.trim());
            if (material != null) {
                this.bannedItems.add(material);
            } else {
                this.plugin.getLogger().warning("[CelestBanItem] Invalid material in banned-items: " + itemName);
            }
        }

        // Load scalar settings
        this.maxWarnings = this.config.getInt("max-warnings", 2);
        this.banDurationMinutes = this.config.getInt("ban-duration-minutes", 60);
        this.resetWarningsAfterBan = this.config.getBoolean("reset-warnings-after-ban", true);
        this.confiscateOnJoin = this.config.getBoolean("confiscate-on-join", true);
        this.banMethod = this.config.getString("ban-method", "internal");
        this.banCommand = this.config.getString("ban-command", "tempban %player% 60m [CelestBanItem] Vi pham vat pham cam");

        // Load webhook settings
        this.webhookEnabled = this.config.getBoolean("discord-webhook.enabled", false);
        this.webhookUrl = this.config.getString("discord-webhook.webhook-url", "");
        this.webhookBotName = this.config.getString("discord-webhook.bot-name", "CelestBanItem Guard");
        this.webhookAvatarUrl = this.config.getString("discord-webhook.avatar-url", "https://i.imgur.com/your-logo.png");
        this.webhookNotifyWarning = this.config.getBoolean("discord-webhook.notify-on.warning", true);
        this.webhookNotifyBan = this.config.getBoolean("discord-webhook.notify-on.ban", true);
        this.webhookNotifyConfiscated = this.config.getBoolean("discord-webhook.notify-on.item-confiscated", true);
        this.webhookNotifyAdmin = this.config.getBoolean("discord-webhook.notify-on.admin-actions", true);

        // Load messages
        this.messages.clear();
        ConfigurationSection messagesSection = this.config.getConfigurationSection("messages");
        if (messagesSection != null) {
            for (String key : messagesSection.getKeys(false)) {
                String message = messagesSection.getString(key);
                if (message != null) {
                    this.messages.put(key, message);
                }
            }
        }
    }

    /**
     * Saves the current banned items to config.yml and flushes to disk.
     */
    public synchronized void save() {
        List<String> list = this.bannedItems.stream()
                .map(Material::name)
                .sorted()
                .toList();
        this.config.set("banned-items", list);
        this.plugin.saveConfig();
    }

    /**
     * Adds a material to the banned items set and saves the configuration.
     *
     * @param material the material to ban
     * @return true if the item was added (not previously present), false otherwise
     */
    public boolean addBannedItem(Material material) {
        if (material == null) {
            return false;
        }
        boolean added = this.bannedItems.add(material);
        if (added) {
            save();
        }
        return added;
    }

    /**
     * Removes a material from the banned items set and saves the configuration.
     *
     * @param material the material to unban
     * @return true if the item was removed (was previously present), false otherwise
     */
    public boolean removeBannedItem(Material material) {
        if (material == null) {
            return false;
        }
        boolean removed = this.bannedItems.remove(material);
        if (removed) {
            save();
        }
        return removed;
    }

    /**
     * Checks if a material is in the banned items set.
     *
     * @param material the material to check
     * @return true if banned, false otherwise
     */
    public boolean isBanned(Material material) {
        if (material == null) {
            return false;
        }
        return this.bannedItems.contains(material);
    }

    /**
     * Returns an unmodifiable view of the banned items set.
     *
     * @return unmodifiable set of banned materials
     */
    public Set<Material> getBannedItems() {
        return Collections.unmodifiableSet(this.bannedItems);
    }

    /**
     * Gets a message by key from the messages map.
     * If the message is not found, returns the key.
     * Prepends the prefix from the messages map (key "prefix") if it exists
     * and the requested key is not "prefix".
     *
     * @param key the message key
     * @return formatted message with prefix, or the key if not found
     */
    public String getMessage(String key) {
        if (key == null) {
            return "";
        }
        String raw = this.messages.get(key);
        if (raw == null) {
            return key;
        }
        if ("prefix".equalsIgnoreCase(key)) {
            return raw;
        }
        String prefix = this.messages.get("prefix");
        if (prefix != null && !prefix.isEmpty()) {
            return prefix + raw;
        }
        return raw;
    }

    /**
     * Gets a raw message by key from the messages map without prepending prefix.
     * If the message is not found, returns the key.
     *
     * @param key the message key
     * @return raw message without prefix, or the key if not found
     */
    public String getRawMessage(String key) {
        if (key == null) {
            return "";
        }
        return this.messages.getOrDefault(key, key);
    }

    // Getters

    public JavaPlugin getPlugin() {
        return this.plugin;
    }

    public FileConfiguration getConfig() {
        return this.config;
    }

    public int getMaxWarnings() {
        return this.maxWarnings;
    }

    public int getBanDurationMinutes() {
        return this.banDurationMinutes;
    }

    public boolean isResetWarningsAfterBan() {
        return this.resetWarningsAfterBan;
    }

    public boolean isConfiscateOnJoin() {
        return this.confiscateOnJoin;
    }

    public String getBanMethod() {
        return this.banMethod;
    }

    public String getBanCommand() {
        return this.banCommand;
    }

    public boolean isWebhookEnabled() {
        return this.webhookEnabled;
    }

    public String getWebhookUrl() {
        return this.webhookUrl;
    }

    public String getWebhookBotName() {
        return this.webhookBotName;
    }

    public String getWebhookAvatarUrl() {
        return this.webhookAvatarUrl;
    }

    public boolean isWebhookNotifyWarning() {
        return this.webhookNotifyWarning;
    }

    public boolean isWebhookNotifyBan() {
        return this.webhookNotifyBan;
    }

    public boolean isWebhookNotifyConfiscated() {
        return this.webhookNotifyConfiscated;
    }

    public boolean isWebhookNotifyAdmin() {
        return this.webhookNotifyAdmin;
    }

    public Map<String, String> getMessages() {
        return Collections.unmodifiableMap(this.messages);
    }
}

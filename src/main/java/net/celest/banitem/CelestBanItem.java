package net.celest.banitem;

import net.celest.banitem.command.CelestBanCommand;
import net.celest.banitem.config.ConfigManager;
import net.celest.banitem.database.DatabaseManager;
import net.celest.banitem.listener.CraftBanListener;
import net.celest.banitem.listener.ItemBanListener;
import net.celest.banitem.listener.LoginBanListener;
import net.celest.banitem.manager.BanListManager;
import net.celest.banitem.manager.WarningManager;
import net.celest.banitem.util.FoliaLib;
import net.celest.banitem.util.MessageUtil;
import net.celest.banitem.webhook.DiscordWebhookSender;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class CelestBanItem extends JavaPlugin {

    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private BanListManager banListManager;
    private WarningManager warningManager;
    private DiscordWebhookSender webhookSender;
    private FoliaLib foliaLib;

    @Override
    public void onEnable() {
        // Initialize FoliaLib helper
        foliaLib = new FoliaLib(this);

        // Initialize config manager (loads config.yml)
        configManager = new ConfigManager(this);
        databaseManager = new DatabaseManager(this);

        // Initialize managers (SQLite backed)
        banListManager = new BanListManager(this, configManager, databaseManager);
        warningManager = new WarningManager(this, configManager, databaseManager);

        // Initialize webhook sender
        webhookSender = new DiscordWebhookSender(this, configManager);

        // Remove recipes for banned items
        banListManager.removeRecipes();

        // Register event listeners
        getServer().getPluginManager().registerEvents(
                new ItemBanListener(this, configManager, banListManager, webhookSender, foliaLib, warningManager), this);
        getServer().getPluginManager().registerEvents(
                new CraftBanListener(this, configManager, banListManager, warningManager, webhookSender, foliaLib), this);
        getServer().getPluginManager().registerEvents(
                new LoginBanListener(warningManager, configManager), this);

        // Register commands
        CelestBanCommand commandHandler = new CelestBanCommand(
                this, configManager, banListManager, warningManager, webhookSender);

        PluginCommand cmd = getCommand("celestbanitem");
        if (cmd != null) {
            cmd.setExecutor(commandHandler);
            cmd.setTabCompleter(commandHandler);
        }

        printStartupBanner();
    }

    @Override
    public void onDisable() {
        // Close SQLite connection
        if (databaseManager != null) {
            databaseManager.close();
        }
        printShutdownBanner();
    }

    private void printStartupBanner() {
        boolean isFolia = isRunningFolia();
        String platform = isFolia ? "&dFolia 1.21.x &7(&aMulti-threaded&7)" : "&bPaper 1.21.x &7(&aOptimized&7)";
        int bannedCount = banListManager != null ? banListManager.getBannedItems().size() : 0;
        String webhookStatus = configManager.isWebhookEnabled()
                ? "&aĐã kích hoạt &7(&e" + configManager.getWebhookBotName() + "&7)"
                : "&7Tắt";

        String[] banner = new String[] {
            "",
            "&b   ___ ___ _    ___ ___ _____   ___   _   _  _ _____ ___ __  __ ",
            "&b  / __| __| |  | __/ __|_   _| | _ ) /_\\ | \\| |_   _| __|  \\/  |",
            "&3 | (__| _|| |__| _|\\__ \\ | |   | _ \\/ _ \\| .` | | | | _|| |\\/| |",
            "&3  \\___|___|____|___|___/ |_|   |___/_/ \\_\\_|\\_| |_| |___|_|  |_|",
            "&8  ─────────────────────────────────────────────────────────────",
            "&7  » &bPhiên bản       &8: &f" + getDescription().getVersion() + " &7(&aĐang hoạt động&7)",
            "&7  » &bNền tảng        &8: " + platform,
            "&7  » &bCơ sở dữ liệu   &8: &aSQLite &7(&eWAL Mode&7) &8• &7celestbanitem.db",
            "&7  » &bVật phẩm cấm    &8: &c" + bannedCount + " vật phẩm &7đang được bảo vệ",
            "&7  » &bCảnh cáo tối đa &8: &e" + configManager.getMaxWarnings() + " lần &7(Vi phạm -> Ban &c" + configManager.getBanDurationMinutes() + " phút&7)",
            "&7  » &bDiscord Webhook &8: " + webhookStatus,
            "&7  » &bTác giả         &8: &d&latk_meow",
            "&8  ─────────────────────────────────────────────────────────────",
            "&a  ✔ Khởi động thành công! Hệ thống bảo vệ máy chủ đã sẵn sàng.",
            "&8  ─────────────────────────────────────────────────────────────",
            ""
        };

        for (String line : banner) {
            Bukkit.getConsoleSender().sendMessage(MessageUtil.colorize(line));
        }
    }

    private void printShutdownBanner() {
        String[] shutdown = new String[] {
            "",
            "&8  ─────────────────────────────────────────────────────────────",
            "&c  [CelestBanItem] &7Đã tắt plugin. Database SQLite đã đóng an toàn!",
            "&8  ─────────────────────────────────────────────────────────────",
            ""
        };
        for (String line : shutdown) {
            Bukkit.getConsoleSender().sendMessage(MessageUtil.colorize(line));
        }
    }

    private boolean isRunningFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public BanListManager getBanListManager() {
        return banListManager;
    }

    public WarningManager getWarningManager() {
        return warningManager;
    }

    public DiscordWebhookSender getWebhookSender() {
        return webhookSender;
    }

    public FoliaLib getFoliaLib() {
        return foliaLib;
    }
}

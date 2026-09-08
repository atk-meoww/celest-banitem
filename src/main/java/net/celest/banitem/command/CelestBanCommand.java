package net.celest.banitem.command;

import net.celest.banitem.config.ConfigManager;
import net.celest.banitem.manager.BanListManager;
import net.celest.banitem.manager.WarningManager;
import net.celest.banitem.util.MessageUtil;
import net.celest.banitem.webhook.DiscordWebhookSender;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class CelestBanCommand implements CommandExecutor, TabCompleter {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final BanListManager banListManager;
    private final WarningManager warningManager;
    private final DiscordWebhookSender webhookSender;

    private static final List<String> SUBCOMMANDS = List.of(
            "help", "hand", "add", "remove", "list", "reload", "warnings", "resetwarnings", "testwebhook"
    );

    public CelestBanCommand(JavaPlugin plugin, ConfigManager configManager,
                            BanListManager banListManager, WarningManager warningManager,
                            DiscordWebhookSender webhookSender) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.banListManager = banListManager;
        this.warningManager = warningManager;
        this.webhookSender = webhookSender;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("celestbanitem.admin")) {
            MessageUtil.sendMessage(sender, configManager.getMessage("no-permission"));
            return true;
        }

        if (args.length == 0) {
            sendHelpMenu(sender);
            return true;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "help" -> sendHelpMenu(sender);
            case "hand" -> handleHand(sender);
            case "add" -> handleAdd(sender, args);
            case "remove" -> handleRemove(sender, args);
            case "list" -> handleList(sender);
            case "reload" -> handleReload(sender);
            case "warnings" -> handleWarnings(sender, args);
            case "resetwarnings" -> handleResetWarnings(sender, args);
            case "testwebhook" -> handleTestWebhook(sender);
            default -> sendHelpMenu(sender);
        }

        return true;
    }

    private void sendHelpMenu(CommandSender sender) {
        String[] help = new String[]{
            "&8&m────────────────&r &b&lCELEST BANITEM &8&m────────────────",
            " &e» &b/cban hand &8- &fCấm vật phẩm đang cầm trên tay",
            " &e» &b/cban add <item> &8- &fThêm vật phẩm vào danh sách cấm",
            " &e» &b/cban remove <item> &8- &fGỡ vật phẩm khỏi danh sách cấm",
            " &e» &b/cban list &8- &fXem toàn bộ danh sách vật phẩm cấm",
            " &e» &b/cban reload &8- &fTải lại cấu hình & danh sách cấm",
            " &e» &b/cban warnings <player> &8- &fXem cảnh cáo của người chơi",
            " &e» &b/cban resetwarnings <player> &8- &fReset cảnh cáo về 0",
            " &e» &b/cban testwebhook &8- &fGửi tin nhắn test tới Discord",
            " &7&oPlugin developed by atk_meow",
            "&8&m──────────────────────────────────────────────"
        };
        for (String line : help) {
            MessageUtil.sendMessage(sender, line);
        }
    }

    private void handleAdd(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.sendMessage(sender, MessageUtil.colorize(
                    configManager.getRawMessage("prefix") + "&eCú pháp: &f/cban add <MATERIAL>"));
            return;
        }

        Material material = Material.matchMaterial(args[1].toUpperCase());
        if (material == null || material.isAir()) {
            String msg = configManager.getMessage("invalid-material")
                    .replace("%material%", args[1]);
            MessageUtil.sendMessage(sender, msg);
            return;
        }

        boolean added = banListManager.addBannedItem(material);
        if (added) {
            String msg = configManager.getMessage("item-added")
                    .replace("%item%", material.name());
            MessageUtil.sendMessage(sender, msg);
            webhookSender.sendAdminAction(sender.getName(), "Them vat pham cam", material.name());
        } else {
            String msg = configManager.getMessage("item-already-banned")
                    .replace("%item%", material.name());
            MessageUtil.sendMessage(sender, msg);
        }
    }

    private void handleHand(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendMessage(sender, MessageUtil.colorize("&cLenh nay chi dung duoc trong game!"));
            return;
        }

        Material material = player.getInventory().getItemInMainHand().getType();
        if (material == null || material.isAir()) {
            MessageUtil.sendMessage(sender, MessageUtil.colorize(
                    configManager.getRawMessage("prefix") + "&cBan dang khong cam gi tren tay!"));
            return;
        }

        boolean added = banListManager.addBannedItem(material);
        if (added) {
            String msg = configManager.getMessage("item-added")
                    .replace("%item%", material.name());
            MessageUtil.sendMessage(sender, msg);
            webhookSender.sendAdminAction(sender.getName(), "Cam vat pham tu tay", material.name());
        } else {
            String msg = configManager.getMessage("item-already-banned")
                    .replace("%item%", material.name());
            MessageUtil.sendMessage(sender, msg);
        }
    }

    private void handleRemove(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.sendMessage(sender, MessageUtil.colorize(
                    configManager.getRawMessage("prefix") + "&eCú pháp: &f/cban remove <MATERIAL>"));
            return;
        }

        Material material = Material.matchMaterial(args[1].toUpperCase());
        if (material == null) {
            String msg = configManager.getMessage("invalid-material")
                    .replace("%material%", args[1]);
            MessageUtil.sendMessage(sender, msg);
            return;
        }

        boolean removed = banListManager.removeBannedItem(material);
        if (removed) {
            String msg = configManager.getMessage("item-removed")
                    .replace("%item%", material.name());
            MessageUtil.sendMessage(sender, msg);
            webhookSender.sendAdminAction(sender.getName(), "Go vat pham cam", material.name());
        } else {
            String msg = configManager.getMessage("item-not-banned")
                    .replace("%item%", material.name());
            MessageUtil.sendMessage(sender, msg);
        }
    }

    private void handleList(CommandSender sender) {
        Set<Material> banned = banListManager.getBannedItems();
        if (banned.isEmpty()) {
            MessageUtil.sendMessage(sender, configManager.getMessage("list-empty"));
            return;
        }

        MessageUtil.sendMessage(sender, MessageUtil.colorize("&8&m                                                     "));
        MessageUtil.sendMessage(sender, MessageUtil.colorize("           &c&lDANH SÁCH VẬT PHẨM BỊ CẤM"));
        MessageUtil.sendMessage(sender, "");
        
        int count = 0;
        StringBuilder line = new StringBuilder("  ");
        for (Material mat : banned) {
            line.append("&e").append(mat.name()).append("&7, ");
            count++;
            if (count % 3 == 0) {
                // Drop the last comma and space
                line.setLength(line.length() - 2);
                MessageUtil.sendMessage(sender, MessageUtil.colorize(line.toString()));
                line = new StringBuilder("  ");
            }
        }
        if (count % 3 != 0) {
            line.setLength(line.length() - 2);
            MessageUtil.sendMessage(sender, MessageUtil.colorize(line.toString()));
        }
        
        MessageUtil.sendMessage(sender, "");
        MessageUtil.sendMessage(sender, MessageUtil.colorize("        &7Tổng cộng có &c" + banned.size() + " &7vật phẩm bị cấm."));
        MessageUtil.sendMessage(sender, MessageUtil.colorize("&8&m                                                     "));
    }

    private void handleReload(CommandSender sender) {
        banListManager.reload();
        MessageUtil.sendMessage(sender, configManager.getMessage("reload-success"));
    }

    private void handleWarnings(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.sendMessage(sender, MessageUtil.colorize(
                    configManager.getRawMessage("prefix") + "&eCú pháp: &f/cban warnings <tên_player>"));
            return;
        }

        String playerName = args[1];
        UUID uuid = resolvePlayerUUID(playerName);

        if (uuid == null) {
            String msg = configManager.getMessage("player-not-found")
                    .replace("%player%", playerName);
            MessageUtil.sendMessage(sender, msg);
            return;
        }

        int warnings = warningManager.getWarnings(uuid);
        int maxWarnings = configManager.getMaxWarnings();

        String msg = configManager.getMessage("warnings-info")
                .replace("%player%", playerName)
                .replace("%warnings%", String.valueOf(warnings))
                .replace("%max%", String.valueOf(maxWarnings));
        MessageUtil.sendMessage(sender, msg);

        if (warningManager.isBanned(uuid)) {
            long remaining = warningManager.getRemainingBanMinutes(uuid);
            MessageUtil.sendMessage(sender, MessageUtil.colorize(
                    "&c  => Dang bi ban, con lai: &e" + remaining + " phut"));
        }
    }

    private void handleResetWarnings(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.sendMessage(sender, MessageUtil.colorize(
                    configManager.getRawMessage("prefix") + "&eCú pháp: &f/cban resetwarnings <tên_player>"));
            return;
        }

        String playerName = args[1];
        UUID uuid = resolvePlayerUUID(playerName);

        if (uuid == null) {
            String msg = configManager.getMessage("player-not-found")
                    .replace("%player%", playerName);
            MessageUtil.sendMessage(sender, msg);
            return;
        }

        warningManager.resetWarnings(uuid);
        warningManager.clearBan(uuid);

        String msg = configManager.getMessage("warnings-reset")
                .replace("%player%", playerName);
        MessageUtil.sendMessage(sender, msg);
        webhookSender.sendAdminAction(sender.getName(), "Reset canh cao", playerName);
    }

    private void handleTestWebhook(CommandSender sender) {
        if (!configManager.isWebhookEnabled()) {
            MessageUtil.sendMessage(sender, configManager.getMessage("webhook-disabled"));
            return;
        }

        webhookSender.sendTest();
        MessageUtil.sendMessage(sender, configManager.getMessage("webhook-test-sent"));
    }

    private UUID resolvePlayerUUID(String name) {
        // Try online players first
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online.getUniqueId();

        // Try cached offline player (Paper API)
        OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(name);
        if (offline != null) return offline.getUniqueId();

        // Fallback to potentially blocking lookup
        @SuppressWarnings("deprecation")
        OfflinePlayer fallback = Bukkit.getOfflinePlayer(name);
        if (fallback.hasPlayedBefore() || fallback.isOnline()) {
            return fallback.getUniqueId();
        }
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("celestbanitem.admin")) return Collections.emptyList();

        if (args.length == 1) {
            return SUBCOMMANDS.stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase();
            String partial = args[1].toUpperCase();

            return switch (sub) {
                case "add" -> Arrays.stream(Material.values())
                        .filter(m -> !m.isAir() && m.isItem())
                        .map(Material::name)
                        .filter(n -> n.startsWith(partial))
                        .limit(50)
                        .collect(Collectors.toList());
                case "remove" -> banListManager.getBannedItems().stream()
                        .map(Material::name)
                        .filter(n -> n.startsWith(partial))
                        .collect(Collectors.toList());
                case "warnings", "resetwarnings" -> Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
                default -> Collections.emptyList();
            };
        }

        return Collections.emptyList();
    }
}

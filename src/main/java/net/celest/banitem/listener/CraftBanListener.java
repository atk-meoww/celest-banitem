package net.celest.banitem.listener;

import net.celest.banitem.config.ConfigManager;
import net.celest.banitem.manager.BanListManager;
import net.celest.banitem.manager.WarningManager;
import net.celest.banitem.util.FoliaLib;
import net.celest.banitem.util.MessageUtil;
import net.celest.banitem.webhook.DiscordWebhookSender;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.Map;

public class CraftBanListener implements Listener {
    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final BanListManager banListManager;
    private final WarningManager warningManager;
    private final DiscordWebhookSender webhookSender;
    private final FoliaLib foliaLib;

    public CraftBanListener(JavaPlugin plugin, ConfigManager configManager, BanListManager banListManager, WarningManager warningManager, DiscordWebhookSender webhookSender, FoliaLib foliaLib) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.banListManager = banListManager;
        this.warningManager = warningManager;
        this.webhookSender = webhookSender;
        this.foliaLib = foliaLib;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCraftItem(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (player.hasPermission("celestbanitem.bypass")) return;

        ItemStack result = event.getRecipe().getResult();
        if (result == null || !banListManager.isBanned(result.getType())) return;

        event.setCancelled(true);
        
        int warnings = warningManager.addWarning(player.getUniqueId(), player.getName());
        int maxWarnings = configManager.getMaxWarnings();
        
        String rawWarning = configManager.getRawMessage("warning");
        String warningMsg = MessageUtil.formatMessage(rawWarning, Map.of(
            "%warnings%", String.valueOf(warnings),
            "%max%", String.valueOf(maxWarnings),
            "%item%", result.getType().name()
        ));
        MessageUtil.sendMessage(player, configManager.getMessage("prefix") + warningMsg);
        
        webhookSender.sendWarning(player, result.getType(), warnings, maxWarnings);
        
        if (warnings >= maxWarnings) {
            String banMethod = configManager.getBanMethod();
            boolean resetAfter = configManager.isResetWarningsAfterBan();
            
            if ("internal".equalsIgnoreCase(banMethod)) {
                long durationMinutes = configManager.getBanDurationMinutes();
                long expiry = System.currentTimeMillis() + (durationMinutes * 60 * 1000L);
                warningManager.setBanExpiry(player.getUniqueId(), expiry);
                
                if (resetAfter) {
                    warningManager.resetWarnings(player.getUniqueId());
                }
                
                String rawBanMsg = configManager.getRawMessage("banned");
                String banMsg = MessageUtil.formatMessage(rawBanMsg, Map.of(
                    "%duration%", String.valueOf(durationMinutes)
                ));
                
                Component kickComponent = LegacyComponentSerializer.legacySection()
                    .deserialize(MessageUtil.colorize(banMsg));
                    
                foliaLib.runOnEntity(player, () -> player.kick(kickComponent));
                webhookSender.sendBan(player, result.getType(), (int) durationMinutes);
            } else if ("command".equalsIgnoreCase(banMethod)) {
                String command = configManager.getBanCommand().replace("%player%", player.getName());
                foliaLib.runOnGlobal(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
                
                if (resetAfter) {
                    warningManager.resetWarnings(player.getUniqueId());
                }
                webhookSender.sendBan(player, result.getType(), configManager.getBanDurationMinutes());
            }
        }
    }
}

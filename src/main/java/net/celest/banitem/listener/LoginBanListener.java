package net.celest.banitem.listener;

import net.celest.banitem.config.ConfigManager;
import net.celest.banitem.manager.WarningManager;
import net.celest.banitem.util.MessageUtil;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.Map;
import java.util.UUID;

public class LoginBanListener implements Listener {
    private final WarningManager warningManager;
    private final ConfigManager configManager;

    public LoginBanListener(WarningManager warningManager, ConfigManager configManager) {
        this.warningManager = warningManager;
        this.configManager = configManager;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAsyncPlayerPreLogin(AsyncPlayerPreLoginEvent event) {
        UUID uuid = event.getUniqueId();
        
        if (warningManager.isBanned(uuid)) {
            long remainingMinutes = warningManager.getRemainingBanMinutes(uuid);
            
            String rawMessage = configManager.getRawMessage("login-banned");
            String message = MessageUtil.formatMessage(rawMessage, Map.of(
                "%remaining%", String.valueOf(remainingMinutes)
            ));
            
            event.disallow(
                AsyncPlayerPreLoginEvent.Result.KICK_BANNED,
                LegacyComponentSerializer.legacySection().deserialize(MessageUtil.colorize(message))
            );
        }
    }
}

package net.celest.banitem.webhook;

import net.celest.banitem.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.logging.Level;

public class DiscordWebhookSender {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final HttpClient httpClient;

    public DiscordWebhookSender(JavaPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.httpClient = HttpClient.newHttpClient();
    }

    public void send(WebhookEmbedBuilder embed) {
        if (!configManager.isWebhookEnabled()) return;

        String webhookUrl = configManager.getWebhookUrl();
        if (webhookUrl == null || webhookUrl.isEmpty() || webhookUrl.contains("YOUR_WEBHOOK_URL_HERE")) return;

        String botName = configManager.getWebhookBotName();
        String avatarUrl = configManager.getWebhookAvatarUrl();

        StringBuilder payload = new StringBuilder();
        payload.append("{");
        if (botName != null && !botName.isEmpty()) {
            payload.append("\"username\":\"").append(escapeJson(botName)).append("\",");
        }
        if (avatarUrl != null && !avatarUrl.isEmpty()) {
            payload.append("\"avatar_url\":\"").append(escapeJson(avatarUrl)).append("\",");
        }
        payload.append("\"embeds\":[").append(embed.toEmbedJson()).append("]}");

        String jsonPayload = payload.toString();

        Bukkit.getAsyncScheduler().runNow(plugin, task -> {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(webhookUrl))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                        .build();

                httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                        .thenAccept(response -> {
                            if (response.statusCode() >= 400) {
                                plugin.getLogger().warning("[Webhook] Discord returned HTTP " + response.statusCode() + ": " + response.body());
                            }
                        })
                        .exceptionally(ex -> {
                            plugin.getLogger().log(Level.WARNING, "[Webhook] Failed to send Discord webhook", ex);
                            return null;
                        });
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "[Webhook] Error preparing webhook request", e);
            }
        });
    }

    public void sendWarning(Player player, Material item, int warnings, int maxWarnings) {
        if (!configManager.isWebhookNotifyWarning()) return;

        Location loc = player.getLocation();
        WebhookEmbedBuilder embed = new WebhookEmbedBuilder()
                .setTitle("\u26a0\ufe0f Canh Bao Vi Pham Vat Pham Cam")
                .setDescription("Nguoi choi da co tinh che tao vat pham bi cam tren server.")
                .setColor(WebhookEmbedBuilder.COLOR_WARNING)
                .setThumbnail("https://crafatar.com/avatars/" + player.getUniqueId() + "?overlay=true")
                .addField("\ud83d\udc64 Nguoi choi", player.getName(), true)
                .addField("\ud83c\udd94 UUID", player.getUniqueId().toString(), true)
                .addField("\ud83d\udce6 Vat pham", item.name(), true)
                .addField("\ud83d\udccd Vi tri", String.format("%s (%.0f, %.0f, %.0f)",
                        loc.getWorld() != null ? loc.getWorld().getName() : "unknown",
                        loc.getX(), loc.getY(), loc.getZ()), true)
                .addField("\u26a0\ufe0f Canh cao", warnings + "/" + maxWarnings, true)
                .addField("\ud83d\udee1\ufe0f Hinh phat", warnings >= maxWarnings ? "TEMPBAN " + configManager.getBanDurationMinutes() + " phut" : "Canh cao", true)
                .setFooter("CelestBanItem Security \u2022 Server Folia 1.21.x");

        send(embed);
    }

    public void sendBan(Player player, Material item, int banMinutes) {
        if (!configManager.isWebhookNotifyBan()) return;

        Location loc = player.getLocation();
        WebhookEmbedBuilder embed = new WebhookEmbedBuilder()
                .setTitle("\ud83d\udd28 Nguoi Choi Bi Tam Khoa")
                .setDescription("Nguoi choi bi tam khoa do vi pham du so lan canh cao.")
                .setColor(WebhookEmbedBuilder.COLOR_BAN)
                .setThumbnail("https://crafatar.com/avatars/" + player.getUniqueId() + "?overlay=true")
                .addField("\ud83d\udc64 Nguoi choi", player.getName(), true)
                .addField("\ud83c\udd94 UUID", player.getUniqueId().toString(), true)
                .addField("\ud83d\udce6 Vat pham vi pham", item.name(), true)
                .addField("\ud83d\udccd Vi tri", String.format("%s (%.0f, %.0f, %.0f)",
                        loc.getWorld() != null ? loc.getWorld().getName() : "unknown",
                        loc.getX(), loc.getY(), loc.getZ()), true)
                .addField("\u23f0 Thoi gian ban", banMinutes + " phut", true)
                .setFooter("CelestBanItem Security \u2022 Server Folia 1.21.x");

        send(embed);
    }

    public void sendConfiscated(Player player, int amount) {
        if (!configManager.isWebhookNotifyConfiscated()) return;

        WebhookEmbedBuilder embed = new WebhookEmbedBuilder()
                .setTitle("\ud83d\udce6 Tich Thu Vat Pham Cam")
                .setDescription("Vat pham cam da bi tich thu tu tui do nguoi choi khi vao server.")
                .setColor(WebhookEmbedBuilder.COLOR_INFO)
                .setThumbnail("https://crafatar.com/avatars/" + player.getUniqueId() + "?overlay=true")
                .addField("\ud83d\udc64 Nguoi choi", player.getName(), true)
                .addField("\ud83c\udd94 UUID", player.getUniqueId().toString(), true)
                .addField("\ud83d\udce6 So luong tich thu", String.valueOf(amount), true)
                .setFooter("CelestBanItem Security \u2022 Server Folia 1.21.x");

        send(embed);
    }

    public void sendAdminAction(String admin, String action, String detail) {
        if (!configManager.isWebhookNotifyAdmin()) return;

        WebhookEmbedBuilder embed = new WebhookEmbedBuilder()
                .setTitle("\ud83d\udee1\ufe0f Hanh Dong Quan Tri")
                .setDescription("Mot hanh dong quan tri da duoc thuc hien.")
                .setColor(WebhookEmbedBuilder.COLOR_SUCCESS)
                .addField("\ud83d\udc64 Admin", admin, true)
                .addField("\ud83d\udcdd Hanh dong", action, true)
                .addField("\ud83d\udcac Chi tiet", detail, false)
                .setFooter("CelestBanItem Security \u2022 Server Folia 1.21.x");

        send(embed);
    }

    public void sendTest() {
        WebhookEmbedBuilder embed = new WebhookEmbedBuilder()
                .setTitle("\u2705 CelestBanItem Webhook Test")
                .setDescription("Day la tin nhan thu nghiem tu CelestBanItem plugin. Webhook dang hoat dong binh thuong!")
                .setColor(WebhookEmbedBuilder.COLOR_INFO)
                .addField("Plugin", "CelestBanItem v1.0.0", true)
                .addField("Server", Bukkit.getServer().getName() + " " + Bukkit.getServer().getVersion(), true)
                .addField("Trang thai", "Webhook ket noi thanh cong!", false)
                .setFooter("CelestBanItem Security \u2022 Server Folia 1.21.x");

        send(embed);
    }

    private String escapeJson(String input) {
        if (input == null) return "";
        return input
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}

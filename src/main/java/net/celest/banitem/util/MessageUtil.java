package net.celest.banitem.util;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Utility class for formatting and sending messages to players and command senders.
 */
public final class MessageUtil {

    private MessageUtil() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Translates '&' color codes to Minecraft color codes.
     *
     * @param message the message to colorize
     * @return the colorized message, or empty string if input is null
     */
    public static String colorize(String message) {
        if (message == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    /**
     * Sends a colorized message to a player.
     *
     * @param player  the player to send the message to
     * @param message the message to colorize and send
     */
    public static void sendMessage(Player player, String message) {
        if (player != null && message != null && !message.isEmpty()) {
            player.sendMessage(colorize(message));
        }
    }

    /**
     * Sends a colorized message to a player's action bar.
     *
     * @param player  the player to send the message to
     * @param message the message to colorize and send
     */
    public static void sendActionBar(Player player, String message) {
        if (player != null && message != null && !message.isEmpty()) {
            player.sendActionBar(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(colorize(message)));
        }
    }

    /**
     * Sends a colorized message to a command sender.
     *
     * @param sender  the command sender to send the message to
     * @param message the message to colorize and send
     */
    public static void sendMessage(CommandSender sender, String message) {
        if (sender != null && message != null && !message.isEmpty()) {
            sender.sendMessage(colorize(message));
        }
    }

    /**
     * Formats a message template by replacing placeholders (%key%) and colorizing.
     *
     * @param template     the message template
     * @param placeholders map of placeholder keys and their replacement values
     * @return formatted and colorized message
     */
    public static String formatMessage(String template, Map<String, String> placeholders) {
        if (template == null) {
            return "";
        }
        String result = template;
        if (placeholders != null && !placeholders.isEmpty()) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                String key = entry.getKey();
                if (key == null) {
                    continue;
                }
                String value = entry.getValue() != null ? entry.getValue() : "";
                String placeholder = (key.startsWith("%") && key.endsWith("%")) ? key : "%" + key + "%";
                result = result.replace(placeholder, value);
            }
        }
        return colorize(result);
    }

    /**
     * Translates '&' color codes for a list of messages.
     *
     * @param messages list of messages to colorize
     * @return list of colorized messages
     */
    public static List<String> colorize(List<String> messages) {
        if (messages == null) {
            return new ArrayList<>();
        }
        List<String> colorized = new ArrayList<>(messages.size());
        for (String message : messages) {
            colorized.add(colorize(message));
        }
        return colorized;
    }
}

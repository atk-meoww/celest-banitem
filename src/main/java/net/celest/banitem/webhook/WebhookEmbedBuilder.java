package net.celest.banitem.webhook;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class WebhookEmbedBuilder {

    public static final int COLOR_WARNING = 0xFFA500;
    public static final int COLOR_BAN = 0xFF0000;
    public static final int COLOR_SUCCESS = 0x00FF00;
    public static final int COLOR_INFO = 0x3498DB;

    private String title;
    private String description;
    private int color;
    private String thumbnailUrl;
    private String footerText;
    private String timestamp;
    private final List<FieldEntry> fields = new ArrayList<>();

    public WebhookEmbedBuilder() {
        this.timestamp = Instant.now().toString();
    }

    public WebhookEmbedBuilder setTitle(String title) {
        this.title = title;
        return this;
    }

    public WebhookEmbedBuilder setDescription(String description) {
        this.description = description;
        return this;
    }

    public WebhookEmbedBuilder setColor(int color) {
        this.color = color;
        return this;
    }

    public WebhookEmbedBuilder setThumbnail(String url) {
        this.thumbnailUrl = url;
        return this;
    }

    public WebhookEmbedBuilder setFooter(String text) {
        this.footerText = text;
        return this;
    }

    public WebhookEmbedBuilder setTimestamp(String iso8601) {
        this.timestamp = iso8601;
        return this;
    }

    public WebhookEmbedBuilder addField(String name, String value, boolean inline) {
        fields.add(new FieldEntry(name, value, inline));
        return this;
    }

    public String toEmbedJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{");

        if (title != null) {
            sb.append("\"title\":\"").append(escapeJson(title)).append("\",");
        }
        if (description != null) {
            sb.append("\"description\":\"").append(escapeJson(description)).append("\",");
        }
        sb.append("\"color\":").append(color).append(",");

        if (thumbnailUrl != null) {
            sb.append("\"thumbnail\":{\"url\":\"").append(escapeJson(thumbnailUrl)).append("\"},");
        }

        if (!fields.isEmpty()) {
            sb.append("\"fields\":[");
            for (int i = 0; i < fields.size(); i++) {
                FieldEntry f = fields.get(i);
                sb.append("{\"name\":\"").append(escapeJson(f.name))
                  .append("\",\"value\":\"").append(escapeJson(f.value))
                  .append("\",\"inline\":").append(f.inline).append("}");
                if (i < fields.size() - 1) sb.append(",");
            }
            sb.append("],");
        }

        if (footerText != null) {
            sb.append("\"footer\":{\"text\":\"").append(escapeJson(footerText)).append("\"},");
        }
        if (timestamp != null) {
            sb.append("\"timestamp\":\"").append(escapeJson(timestamp)).append("\",");
        }

        // Remove trailing comma
        if (sb.charAt(sb.length() - 1) == ',') {
            sb.deleteCharAt(sb.length() - 1);
        }
        sb.append("}");
        return sb.toString();
    }

    public String toJson() {
        return "{\"embeds\":[" + toEmbedJson() + "]}";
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

    private record FieldEntry(String name, String value, boolean inline) {}
}

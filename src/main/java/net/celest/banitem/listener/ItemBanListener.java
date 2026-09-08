package net.celest.banitem.listener;

import net.celest.banitem.config.ConfigManager;
import net.celest.banitem.manager.BanListManager;
import net.celest.banitem.util.FoliaLib;
import net.celest.banitem.util.MessageUtil;
import net.celest.banitem.webhook.DiscordWebhookSender;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;

public class ItemBanListener implements Listener {
    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final BanListManager banListManager;
    private final DiscordWebhookSender webhookSender;
    private final FoliaLib foliaLib;
    private final net.celest.banitem.manager.WarningManager warningManager;

    private final java.util.concurrent.ConcurrentHashMap<java.util.UUID, Long> messageCooldown = new java.util.concurrent.ConcurrentHashMap<>();

    public ItemBanListener(JavaPlugin plugin, ConfigManager configManager, BanListManager banListManager, DiscordWebhookSender webhookSender, FoliaLib foliaLib, net.celest.banitem.manager.WarningManager warningManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.banListManager = banListManager;
        this.webhookSender = webhookSender;
        this.foliaLib = foliaLib;
        this.warningManager = warningManager;
    }

    private void sendCooldownMessage(Player player, String messageKey) {
        long now = System.currentTimeMillis();
        long last = messageCooldown.getOrDefault(player.getUniqueId(), 0L);
        if (now - last > 2000) { // 2 seconds cooldown
            MessageUtil.sendActionBar(player, configManager.getMessage(messageKey));
            messageCooldown.put(player.getUniqueId(), now);
        }
    }

    private void processViolationAndConfiscate(Player player, Material material, ItemStack... itemsToClear) {
        for (ItemStack item : itemsToClear) {
            if (item != null) item.setAmount(0);
        }

        int warnings = warningManager.addWarning(player.getUniqueId(), player.getName());
        int maxWarnings = configManager.getMaxWarnings();
        
        String rawWarning = configManager.getRawMessage("warning");
        String warningMsg = MessageUtil.formatMessage(rawWarning, Map.of(
            "%warnings%", String.valueOf(warnings),
            "%max%", String.valueOf(maxWarnings),
            "%item%", material.name()
        ));
        
        MessageUtil.sendMessage(player, configManager.getMessage("prefix") + warningMsg);
        webhookSender.sendWarning(player, material, warnings, maxWarnings);
        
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
                
                net.kyori.adventure.text.Component kickComponent = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                    .deserialize(MessageUtil.colorize(banMsg));
                    
                foliaLib.runOnEntity(player, () -> player.kick(kickComponent));
                webhookSender.sendBan(player, material, (int) durationMinutes);
            } else if ("command".equalsIgnoreCase(banMethod)) {
                String command = configManager.getBanCommand().replace("%player%", player.getName());
                foliaLib.runOnGlobal(() -> org.bukkit.Bukkit.dispatchCommand(org.bukkit.Bukkit.getConsoleSender(), command));
                
                if (resetAfter) {
                    warningManager.resetWarnings(player.getUniqueId());
                }
                webhookSender.sendBan(player, material, configManager.getBanDurationMinutes());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerItemHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("celestbanitem.bypass")) return;

        ItemStack item = player.getInventory().getItem(event.getNewSlot());
        if (item != null && item.getType() != Material.AIR && banListManager.isBanned(item.getType())) {
            event.setCancelled(true);
            processViolationAndConfiscate(player, item.getType(), item);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerSwapHandItems(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("celestbanitem.bypass")) return;

        ItemStack mainHand = event.getMainHandItem();
        ItemStack offHand = event.getOffHandItem();

        if (mainHand != null && mainHand.getType() != Material.AIR && banListManager.isBanned(mainHand.getType())) {
            event.setCancelled(true);
            processViolationAndConfiscate(player, mainHand.getType(), mainHand);
            return;
        }
        if (offHand != null && offHand.getType() != Material.AIR && banListManager.isBanned(offHand.getType())) {
            event.setCancelled(true);
            processViolationAndConfiscate(player, offHand.getType(), offHand);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("celestbanitem.bypass")) return;

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            org.bukkit.block.Block clickedBlock = event.getClickedBlock();
            if (clickedBlock != null && banListManager.isBanned(clickedBlock.getType())) {
                event.setCancelled(true);
                event.setUseInteractedBlock(Event.Result.DENY);
                processViolationAndConfiscate(player, clickedBlock.getType());
                return;
            }
        }

        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK || event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK) {
            ItemStack mainHand = player.getInventory().getItemInMainHand();
            ItemStack offHand = player.getInventory().getItemInOffHand();

            if (mainHand != null && mainHand.getType() != Material.AIR && banListManager.isBanned(mainHand.getType())) {
                event.setCancelled(true);
                event.setUseItemInHand(Event.Result.DENY);
                processViolationAndConfiscate(player, mainHand.getType(), mainHand);
                return;
            }
            if (offHand != null && offHand.getType() != Material.AIR && banListManager.isBanned(offHand.getType())) {
                event.setCancelled(true);
                event.setUseItemInHand(Event.Result.DENY);
                processViolationAndConfiscate(player, offHand.getType(), offHand);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("celestbanitem.bypass")) return;

        ItemStack item = player.getInventory().getItem(event.getHand());
        if (item != null && item.getType() != Material.AIR && banListManager.isBanned(item.getType())) {
            event.setCancelled(true);
            processViolationAndConfiscate(player, item.getType(), item);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerItemConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("celestbanitem.bypass")) return;

        ItemStack item = event.getItem();
        if (item != null && item.getType() != Material.AIR && banListManager.isBanned(item.getType())) {
            event.setCancelled(true);
            processViolationAndConfiscate(player, item.getType(), item);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("celestbanitem.bypass")) return;

        ItemStack item = event.getItemInHand();
        if (item != null && item.getType() != Material.AIR && banListManager.isBanned(item.getType())) {
            event.setCancelled(true);
            processViolationAndConfiscate(player, item.getType(), item);
        }
    }

    @EventHandler
    public void onPrepareItemCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (result == null || result.getType() == Material.AIR || !banListManager.isBanned(result.getType())) return;

        for (HumanEntity viewer : event.getViewers()) {
            if (viewer instanceof Player && !viewer.hasPermission("celestbanitem.bypass")) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!configManager.isConfiscateOnJoin()) return;
        if (player.hasPermission("celestbanitem.bypass")) return;

        foliaLib.runOnEntity(player, () -> {
            int removedCount = 0;
            ItemStack[] contents = player.getInventory().getContents();
            
            for (int i = 0; i < contents.length; i++) {
                ItemStack item = contents[i];
                if (item != null && item.getType() != Material.AIR && banListManager.isBanned(item.getType())) {
                    removedCount += item.getAmount();
                    player.getInventory().setItem(i, null);
                }
            }

            if (removedCount > 0) {
                String rawMessage = configManager.getRawMessage("item-confiscated");
                String message = MessageUtil.formatMessage(rawMessage, Map.of("%amount%", String.valueOf(removedCount)));
                MessageUtil.sendMessage(player, configManager.getMessage("prefix") + message);
                
                // Assuming webhookSender.sendConfiscated is implemented safely regarding config checks
                webhookSender.sendConfiscated(player, removedCount);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (player.hasPermission("celestbanitem.bypass")) return;
        
        ItemStack currentItem = event.getCurrentItem();
        if (currentItem != null && currentItem.getType() != Material.AIR && banListManager.isBanned(currentItem.getType())) {
            event.setCancelled(true);
            processViolationAndConfiscate(player, currentItem.getType(), currentItem);
            return;
        }

        ItemStack cursor = event.getCursor();
        if (cursor != null && cursor.getType() != Material.AIR && banListManager.isBanned(cursor.getType())) {
            event.setCancelled(true);
            processViolationAndConfiscate(player, cursor.getType(), cursor);
            return;
        }

        if (event.getClick() == org.bukkit.event.inventory.ClickType.NUMBER_KEY) {
            ItemStack hotbarItem = player.getInventory().getItem(event.getHotbarButton());
            if (hotbarItem != null && hotbarItem.getType() != Material.AIR && banListManager.isBanned(hotbarItem.getType())) {
                event.setCancelled(true);
                processViolationAndConfiscate(player, hotbarItem.getType(), hotbarItem);
            }
        }
    }
}

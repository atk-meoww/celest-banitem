package net.celest.banitem.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.TimeUnit;

/**
 * Helper class providing Folia-compatible scheduling methods for Paper and Folia servers.
 */
public class FoliaLib {

    private final JavaPlugin plugin;

    public FoliaLib(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Runs a task asynchronously immediately.
     *
     * @param task the task to run
     */
    public void runAsync(Runnable task) {
        Bukkit.getAsyncScheduler().runNow(plugin, t -> task.run());
    }

    /**
     * Runs a task on the region thread owning the given entity.
     *
     * @param entity the entity whose region thread should run the task
     * @param task   the task to run
     */
    public void runOnEntity(Entity entity, Runnable task) {
        entity.getScheduler().run(plugin, t -> task.run(), null);
    }

    /**
     * Runs a task on the global region scheduler.
     *
     * @param task the task to run
     */
    public void runOnGlobal(Runnable task) {
        Bukkit.getGlobalRegionScheduler().execute(plugin, task);
    }

    /**
     * Runs a task on the region scheduler for a specific location.
     *
     * @param location the location determining the region
     * @param task     the task to run
     */
    public void runOnRegion(Location location, Runnable task) {
        Bukkit.getRegionScheduler().execute(plugin, location, task);
    }

    /**
     * Runs a task asynchronously after a specified delay in milliseconds.
     *
     * @param task    the task to run
     * @param delayMs the delay in milliseconds
     */
    public void runAsyncDelayed(Runnable task, long delayMs) {
        Bukkit.getAsyncScheduler().runDelayed(plugin, t -> task.run(), delayMs, TimeUnit.MILLISECONDS);
    }
}

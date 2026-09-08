# CelestBanItem

**CelestBanItem** is an advanced, highly optimized Item Ban & Security System for Minecraft servers running on **Paper** and **Folia** 1.21.x.

## Features
- **Folia & Paper 1.21.x Support:** Fully compatible with Folia's multi-threaded region architecture and Paper API.
- **Strict Punishments:** Interacting with, holding, or crafting banned items will instantly delete the item and strike the player with a warning.
- **Automated Warning System:** Players who accumulate max warnings are automatically temp-banned (or punished via a custom console command).
- **Discord Webhook Integration:** Instantly receive notifications in your Discord channel when players violate rules or admins update the ban list.
- **SQLite Storage:** Player warnings and ban timers are securely stored in an asynchronous SQLite database using WAL mode for maximum performance.
- **Live Configuration:** Admins can seamlessly add/remove banned items using in-game commands, which automatically syncs to the config.yml.

## Commands & Permissions
| Command | Description | Permission |
|---------|-------------|------------|
| /cban help | Show the help menu | celestbanitem.admin |
| /cban add <material> | Add an item to the ban list | celestbanitem.admin |
| /cban remove <material> | Remove an item from the ban list | celestbanitem.admin |
| /cban hand | Instantly ban the item in your main hand | celestbanitem.admin |
| /cban list | View all banned items | celestbanitem.admin |
| /cban warnings <player> | Check a player's warnings | celestbanitem.admin |
| /cban resetwarnings <player> | Reset a player's warnings to 0 | celestbanitem.admin |
| /cban reload | Reload the configuration | celestbanitem.admin |

**Bypass Permission:** celestbanitem.bypass (Operators have this by default).

## Installation
1. Drop CelestBanItem-1.0.0.jar into your plugins folder.
2. Start the server to generate the default config.yml.
3. Configure the anned-items, Discord Webhook, and Warning limits as you see fit.
4. Use /cban reload or restart your server.

## Developer
Developed by **atk_meow**.

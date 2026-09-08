# PROMPT: Xây dựng Plugin Minecraft – CelestBanItem (Hệ Thống Cấm Vật Phẩm & Phạt Vi Phạm cho Paper / Folia 1.21.x)

Bạn là lập trình viên Minecraft Plugin Senior, am hiểu sâu sắc về kiến trúc **Paper API** và **Folia Multi-threaded API** (Java 21, Maven). Hãy xây dựng một plugin hoàn chỉnh mang tên **CelestBanItem** đáp ứng chính xác và nghiêm ngặt các yêu cầu kiến trúc, chức năng và hiệu năng dưới đây. Plugin phải vận hành ổn định trên cả **Paper 1.21.1+** và **Folia 1.21.1+** (không gây thread-safety exception, không block main/region thread).

---

## 1. Mục Tiêu & Tổng Quan

**CelestBanItem** là giải pháp kiểm soát và cấm các vật phẩm gây mất cân bằng, exploit hoặc crash server. Plugin cho phép quản trị viên cấm vật phẩm theo danh sách `Material`, đồng thời tự động phát hiện, cảnh cáo và trừng phạt người chơi vi phạm.

### Hành vi chặn đối với người chơi không có quyền bypass:
1. **Không thể cầm trên tay** (Main hand & Off hand).
2. **Không thể sử dụng** (Right-click không khí/block, tương tác thực thể, tiêu thụ thức ăn/potion, bắn cung/nỏ).
3. **Không thể đặt xuống** (Block placement).
4. **Khóa công thức chế tạo** (Xóa recipe khỏi server, chặn kết quả craft).
5. **Cảnh cáo khi cố tình lấy item cấm từ bàn chế tạo** (Craft result pick up).
6. **Tự động Tempban** khi người chơi tích lũy đủ số lần cảnh cáo cấu hình (mặc định 2 hoặc 3 lần).
7. **Tịch thu vật phẩm cấm** khi người chơi tham gia server (Confiscate on join - tùy chọn).
8. **Thông báo vi phạm qua Discord Webhook** theo thời gian thực dưới dạng Rich Embed.

---

## 2. Yêu Cầu Môi Trường & Tương Thích Folia 1.21.x

- **Java Version**: Java 21 (LTS).
- **Target Platform**: Paper & Folia 1.21 - 1.21.1+ (Build tool: Maven).
- **Folia Native Support**:
  - Khai báo `folia-supported: true` trong `paper-plugin.yml` (hoặc `plugin.yml`).
  - **TUYỆT ĐỐI KHÔNG** dùng `Bukkit.getScheduler()` truyền thống (gây crash trên Folia).
  - Sử dụng **Folia Scheduler API**:
    - Tác vụ Async (Discord Webhook, I/O database/file): `Bukkit.getAsyncScheduler().runNow(...)`.
    - Tác vụ liên quan tới Người chơi / Entity (Kick, Teleport, Gửi message, Thao tác inventory): `player.getScheduler().run(plugin, task, null)`.
    - Tác vụ liên quan tới Block / Vị trí thế giới: `Bukkit.getRegionScheduler().execute(plugin, location, task)`.
    - Tác vụ toàn cục không gắn với region: `Bukkit.getGlobalRegionScheduler().execute(plugin, task)`.
  - Toàn bộ Cache trong RAM phải thread-safe (`ConcurrentHashMap`, `CopyOnWriteArrayList` hoặc Atomic types).

---

## 3. Hệ Thống Quyền Hạn (Permissions)

| Quyền hạn | Mặc định | Ý nghĩa & Phạm vi |
|---|---|---|
| `celestbanitem.admin` | `op` | Toàn quyền dùng lệnh quản trị (`/cban add`, `remove`, `reload`, `warnings`...) |
| `celestbanitem.bypass` | `op` | Miễn nhiễm toàn bộ kiểm tra cấm vật phẩm (để Staff/OP test vật phẩm bình thường) |

---

## 4. Hệ Thống Lệnh Quản Trị (Admin Commands)

Lệnh gốc: `/celestbanitem` (Các alias: `/cban`, `/cebanitem`, `/banitem`, `/ib`).  
Yêu cầu permission: `celestbanitem.admin`.

- `/cban hand` – Cấm ngay vật phẩm người chơi đang cầm trên tay chính và lưu trực tiếp vào cơ sở dữ liệu SQLite.
- `/cban add <MATERIAL>` – Thêm Material vào danh sách cấm (tự động loại bỏ recipe ngay lập tức và lưu SQLite).
- `/cban remove <MATERIAL>` – Gỡ Material khỏi danh sách cấm trong SQLite.
- `/cban list` – Xem toàn bộ danh sách vật phẩm đang bị cấm (hỗ trợ phân trang nếu danh sách dài).
- `/cban reload` – Tải lại `config.yml`, đồng bộ lại SQLite và danh sách cấm.
- `/cban warnings <player>` – Tra cứu số lần cảnh cáo và lịch sử của người chơi theo tên/UUID.
- `/cban resetwarnings <player>` – Xóa toàn bộ cảnh cáo của người chơi về 0.
- `/cban testwebhook` – Gửi một embed kiểm tra tới Discord Webhook đã cấu hình.

*Yêu cầu kỹ thuật:*
- Hỗ trợ **Tab-Completion** thông minh cho tên Material hợp lệ (`org.bukkit.Material`) và tên người chơi đang online.
- Kiểm tra tính hợp lệ của Material trước khi thêm (tránh lỗi null/AIR).

---

## 5. Cơ Chế Chặn Chi Tiết (Event Interceptions)

Mọi listener phải kiểm tra `player.hasPermission("celestbanitem.bypass")` đầu tiên. Nếu có bypass, return ngay để tối ưu CPU.

### 5.1 Chặn cầm trên tay
- **Sự kiện**: `PlayerItemHeldEvent`, `PlayerSwapHandItemsEvent`.
- **Xử lý**: 
  - Khi người chơi đổi slot hotbar hoặc nhấn F (swap tay phụ), kiểm tra item đích.
  - Nếu là item cấm: `event.setCancelled(true)`, gửi thông báo `cannot-hold`.
  - Bổ sung kiểm tra `InventoryClickEvent` khi người chơi kéo thả trực tiếp item cấm vào slot cầm tay chính hoặc tay phụ.

### 5.2 Chặn sử dụng & tương tác
- **Sự kiện**: `PlayerInteractEvent`, `PlayerInteractEntityEvent`, `PlayerItemConsumeEvent`.
- **Xử lý**:
  - Nếu item ở `Hand.HAND` hoặc `Hand.OFF_HAND` bị cấm: `event.setCancelled(true)`.
  - Chặn các action: `RIGHT_CLICK_AIR`, `RIGHT_CLICK_BLOCK`, click vào Armor Stand, Entity, hoặc ăn/uống potion cấm.
  - Gửi thông báo `cannot-use`.

### 5.3 Chặn đặt khối (Block Placement)
- **Sự kiện**: `BlockPlaceEvent`.
- **Xử lý**:
  - Nếu `event.getItemInHand().getType()` nằm trong danh sách cấm: `event.setCancelled(true)`, gửi thông báo `cannot-place`.

### 5.4 Khóa công thức chế tạo (Recipe Locking)
- **Khi Server khởi động / Plugin Enable / Reload**:
  - Duyệt `Bukkit.recipeIterator()`, nếu `recipe.getResult().getType()` nằm trong danh sách cấm, gọi `iterator.remove()`.
- **Sự kiện `PrepareItemCraftEvent`**:
  - Lắng nghe sự kiện chuẩn bị chế tạo. Nếu `event.getInventory().getResult()` có type cấm, ép kết quả về `null`: `event.getInventory().setResult(null)`.
  - *Lưu ý*: Không phạt cảnh cáo ở bước này (người chơi chỉ mới thử đặt nguyên liệu).

### 5.5 Tịch thu khi đăng nhập (`confiscate-on-join`)
- **Sự kiện**: `PlayerJoinEvent`.
- **Xử lý**: Nếu cấu hình bật `confiscate-on-join: true`:
  - Dùng `player.getScheduler().run(...)` quét toàn bộ inventory (gồm hotbar, storage, armor, offhand, enderchest nếu bật).
  - Xóa sạch item cấm, thông báo cho người chơi số lượng đã bị thu hồi và gửi log Discord Webhook.

---

## 6. Hệ Thống Cảnh Cáo & Xử Phạt Tự Động (Warning & Ban System)

### 6.1 Bắt quả tang cố tình chế tạo
- **Sự kiện**: `CraftItemEvent`.
- **Điều kiện vi phạm**: Người chơi click hoặc Shift-Click vào ô kết quả (Result Slot) khi vật phẩm đó là vật phẩm cấm.
- **Xử phạt**:
  1. Hủy sự kiện ngay lập tức (`event.setCancelled(true)`).
  2. Cộng `+1` cảnh cáo vào hồ sơ UUID của người chơi.
  3. Gửi thông báo cảnh cáo với nội dung chuẩn thương hiệu server:  
     `&c[CELESTBANITEM] &eVAT PHAM NAY DG BI CAM O SERVER %warnings%/%max%`
  4. Gửi thông báo cảnh báo qua Discord Webhook.

### 6.2 Xử lý khi đạt giới hạn cảnh cáo (`max-warnings`)
- Khi số cảnh cáo `>= max-warnings` (mặc định là `2` hoặc `3` tùy config):
  - **Nếu `ban-method: "internal"`**:
    - Tính thời gian hết hạn: `banExpiry = System.currentTimeMillis() + (banDurationMinutes * 60 * 1000L)`.
    - Lưu vào `warnings.yml` hoặc SQLite theo UUID.
    - Kick người chơi qua `player.getScheduler().run(plugin, () -> player.kick(banMessage), null)`.
    - Kiểm tra khi vào lại: Lắng nghe `AsyncPlayerPreLoginEvent`, nếu còn hạn ban thì:
      ```java
      event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, formatBanExpiryMessage(remainingMinutes));
      ```
    - Nếu bật `reset-warnings-after-ban: true`: Đặt lại số cảnh cáo về 0 sau khi hết hạn hoặc khi thi hành ban.
  - **Nếu `ban-method: "command"`**:
    - Thực thi console command trên `GlobalRegionScheduler`:
      Ví dụ: `tempban %player% 60m Vi pham che tao vat pham cam [CelestBanItem]`.
  - Gửi thông báo hình phạt Ban lên Discord Webhook (màu đỏ đậm).

---

## 7. Tích Hợp Discord Webhook

- Sử dụng `java.net.http.HttpClient` không đồng bộ (`CompletableFuture`) để gửi HTTP POST request mà không phụ thuộc thư viện ngoài nặng nề, đảm bảo không lag server.
- Payload dạng chuẩn Discord JSON Embed:
  - **Title**: Thông báo vi phạm vật phẩm cấm `[CelestBanItem]`
  - **Color**:
    - Cảnh cáo: Vàng cam (`0xFFA500`).
    - Ban: Đỏ rực (`0xFF0000`).
    - Thêm/Xóa item cấm: Xanh lá (`0x00FF00`).
  - **Fields**:
    - Tên người chơi & UUID.
    - Vật phẩm vi phạm (Material).
    - Vị trí vi phạm (World, X, Y, Z).
    - Số lần cảnh cáo hiện tại (`1/2`, `2/2`...).
    - Hình phạt thi hành (Cảnh cáo / Tempban 60 phút).
  - **Thumbnail**: Ảnh avatar người chơi qua API crafatar hoặc minotar:  
    `https://crafatar.com/avatars/{uuid}?overlay=true`.
  - **Footer**: `CelestBanItem Security • Server Folia 1.21.x` kèm Timestamp.

---

## 8. Kiến Trúc & Cấu Trúc Mã Nguồn Đề Xuất

```
net.celest.banitem
├── CelestBanItem.java                  // Main plugin class (Folia lifecycle & scheduler)
├── config/
│   └── ConfigManager.java              // Quản lý config.yml & messages
├── database/
│   └── DatabaseManager.java            // Quản lý kết nối SQLite (celestbanitem.db) WAL mode
├── manager/
│   ├── BanListManager.java             // Quản lý danh sách Material bị cấm qua SQLite, xóa recipe
│   └── WarningManager.java             // Quản lý cảnh cáo, lưu trữ SQLite, ban expiry
├── listener/
│   ├── ItemBanListener.java            // Bắt sự kiện cầm, dùng, đặt, craft
│   ├── CraftBanListener.java           // Xử lý CraftItemEvent, tăng cảnh cáo
│   └── LoginBanListener.java           // AsyncPlayerPreLoginEvent kiểm tra ban nội bộ
├── webhook/
│   ├── DiscordWebhookSender.java       // Gửi HTTP POST JSON payload qua HttpClient
│   └── WebhookEmbedBuilder.java        // Xây dựng JSON format Discord embed
├── command/
│   ├── CelestBanCommand.java           // CommandExecutor chính
│   └── CelestBanTabCompleter.java      // Tab completer mượt mà
└── util/
    ├── FoliaLib.java                   // Helper bọc tương thích Folia & Paper Scheduler
    └── MessageUtil.java                // Hỗ trợ mã màu Legacy (&), MiniMessage (nếu có), Hex colors
```

---

## 9. File Cấu Hình Mẫu

### `config.yml`
```yaml
# ==========================================================
#                   CELEST BANITEM CONFIG
#             Ho tro Paper & Folia 1.21.x (Java 21)
# ==========================================================

# Danh sach cac Material bi cam triet de tren server
banned-items:
  - NETHERITE_INGOT
  - NETHERITE_CHESTPLATE
  - BEACON
  - TNT_MINECART
  - END_CRYSTAL
  - RESPAWN_ANCHOR

# He thong canh cao
max-warnings: 2                    # So lan toi da truoc khi bi ban (Mac dinh: 2)
ban-duration-minutes: 60           # Thoi gian ban tinh bang phut (60 phut)
reset-warnings-after-ban: true      # Reset ve 0 sau khi bi phat ban
confiscate-on-join: true           # Tu dong thu hoi item cam khi nguoi choi vao server

# Phuong thuc ban: "internal" (tich hop san) hoac "command" (goi plugin ban ngoai)
ban-method: "internal"
ban-command: "tempban %player% 60m [CelestBanItem] Vi pham vat pham cam"

# Tich hop Discord Webhook
discord-webhook:
  enabled: true
  webhook-url: "https://discord.com/api/webhooks/YOUR_WEBHOOK_URL_HERE"
  bot-name: "CelestBanItem Guard"
  avatar-url: "https://i.imgur.com/your-logo.png"
  notify-on:
    warning: true
    ban: true
    item-confiscated: true
    admin-actions: true

# Tin nhan thong bao (Ho tro ma mau &)
messages:
  prefix: "&8[&bCelest&fBanItem&8] &r"
  no-permission: "&cBan khong co quyen su dung lenh nay."
  cannot-hold: "&c[CELESTBANITEM] &cBan khong the cam vat pham nay tren tay!"
  cannot-use: "&c[CELESTBANITEM] &cVat pham nay da bi cam su dung tren server!"
  cannot-place: "&c[CELESTBANITEM] &cBan khong the dat vat pham nay xuong!"
  warning: "&c[CELESTBANITEM] &eVAT PHAM NAY DG BI CAM O SERVER %warnings%/%max%"
  banned: "&4Ban da bi tam khoa %duration% phut do co tinh che tao vat pham bi cam!"
  login-banned: "&cBan dang bi cam vao server do vi pham che tao vat pham bi cam!\n&eThoi gian con lai: &f%remaining% phut."
  item-confiscated: "&e[CELESTBANITEM] &cDa tich thu %amount% vat pham bi cam khoi tui do cua ban!"
  item-added: "&aDa them thanh cong &e%item% &avao danh sach cam."
  item-removed: "&aDa go &e%item% &akhoi danh sach cam."
  item-already-banned: "&eVat pham &6%item% &ada co trong danh sach cam roi."
  item-not-banned: "&cVat pham &6%item% &akhong co trong danh sach cam."
  list-header: "&6=== Danh sach vat pham bi cam tren server ==="
  reload-success: "&aDa nap lai cau hinh CelestBanItem thanh cong!"
```

### `paper-plugin.yml`
```yaml
name: CelestBanItem
version: '1.0.0'
main: net.celest.banitem.CelestBanItem
api-version: '1.21'
folia-supported: true
description: Advanced Item Ban & Security System for Paper and Folia 1.21.x
author: CelestMC Team

permissions:
  celestbanitem.admin:
    description: Toan quyen quan ly CelestBanItem
    default: op
  celestbanitem.bypass:
    description: Quyen bo qua toan bo gioi han vat pham cam
    default: op
```

---

## 10. Tiêu Chuẩn Nghiệm Thu & Kiểm Thử (Checklist)

- [ ] **Folia Native Check**: Plugin khởi động không quăng bất kỳ exception nào liên quan `IllegalStateException: Asynchronous entity track` hoặc `Bukkit.getScheduler()`.
- [ ] **Chặn tương tác tức thời**: Thử cầm, quơ, click chuột phải, click chuột trái, đổi tay phụ (`F`) với item cấm -> Hoạt động bị hủy ngay lập tức, thông báo `[CELESTBANITEM]` hiện rõ.
- [ ] **Recipe Removal**: Khi gõ `/cban add RESPAWN_ANCHOR`, công thức biến mất khỏi Recipe Book, đặt nguyên liệu vào crafting table không hiển thị kết quả.
- [ ] **Cảnh cáo chuẩn xác**: Bấm vào ô thành phẩm craft item cấm -> Cảnh cáo tăng `1/2`, thông báo đúng cú pháp `[CELESTBANITEM] VAT PHAM NAY DG BI CAM O SERVER 1/2`.
- [ ] **Trừng phạt tự động**: Bấm lần thứ 2 (`2/2`) -> Ngay lập tức bị kick khỏi server, đăng nhập lại hiển thị thông báo còn `60 phút`.
- [ ] **Discord Webhook**: Ngay sau mỗi lần cảnh cáo và ban, Discord channel nhận được thông báo Embed đẹp mắt, avatar người chơi và chi tiết tọa độ/item cấm.
- [ ] **Bypass Check**: Người có permission `celestbanitem.bypass` sử dụng và chế tạo item bình thường mà không bị cảnh cáo hay giật item.

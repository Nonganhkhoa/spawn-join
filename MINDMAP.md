# SpawnJoin — Sơ đồ tư duy (duyệt trước khi code) · v3

Plugin: **SpawnJoin** · Nền tảng: **Paper 26.2 / Purpur 26.2** · Java **25** · Minecraft **26.2** (protocol 776)

## Đã chốt với bạn (v3)

| Điểm | Quyết định | Hệ quả lên thiết kế |
|---|---|---|
| Lobby vs world chơi | **Cùng 1 server** (lobby chỉ là 1 world) | `storage: SQLITE` (`database.db`) mặc định; MySQL tùy chọn; `/back` không cần bàn giao xuyên server |
| Auth chạy ở đâu | **Trên Velocity (limbo/proxy)** | `network.proxy: VELOCITY` + `login-monitor.location: PROXY` → backend coi mọi người vào là **đã đăng nhập**; tính năng 1.3 do proxy bảo đảm (đăng nhập sai thì không bao giờ tới backend, nên không có vị trí nào bị ghi đè) |
| `join-teleport-on-this-server` | Giữ option, với bạn luôn `true` | Vẫn hữu ích nếu sau này bạn tách backend thứ 2 |
| Giám sát login | `enabled: true`, `log-to-file: true` | Vẫn ghi `logins.log` (ai vào, lúc nào, IP, nguồn `LOGIN (proxy)`) |

> Đã kiểm chứng thực tế (không đoán):
> - `paper-api:26.2.build.135-stable` có thật, class file **major 69 = Java 25**.
> - `purpur 26.2` build mới nhất **2633**; `version.json` = `{id 26.2, java_version 25, protocol 776}`.
> - API 26.2 có: `PlayerQuitEvent.QuitReason` = `DISCONNECTED | KICKED | TIMED_OUT | ERRONEOUS_STATE` (**không có** lý do "chuyển server" → phải tự nhận biết).
> - API 26.2 có: `Player#isTransferred()`, `AsyncPlayerPreLoginEvent#isTransferred()/getHostname()`, `PlayerCommandPreprocessEvent`, `PlayerConnectionCloseEvent`, `AsyncPlayerSpawnLocationEvent`.

---

## 0. Kiến trúc tổng (module map)

```
SpawnJoin
├── core
│   ├── SpawnJoin.java ............ main, vòng đời, nối service, đăng ký lệnh
│   ├── Settings.java ............. đọc config -> field có kiểu
│   └── ConfigMigrator.java ....... nâng cấp config theo config-version + backup
├── flow
│   ├── JoinListener .............. 1.1 + 1.3 (join lần đầu / join lại -> lobby)
│   ├── QuitListener .............. 1.2 + 1.3 + chuyển server (proxy)
│   ├── RespawnListener ........... 1.1 (chết -> spawn đã set, không có -> lobby)
│   └── DeathListener ............. lưu deathPoint cho /back
├── teleport
│   └── Teleporter ................ 1.6 (VANILLA/ASYNC/COMMAND/SPAWN_EVENT + safe-location)
├── auth
│   ├── LoginMonitor .............. 1.3 + 1.7 (trạng thái login, API/event/command, timeout)
│   ├── AuthProvider .............. nhận diện AuthMe / LibreLogin / nLogin / CMI / EVENT
│   └── LoginLog .................. ghi logins.log (ai, khi nào, IP, LOGIN/REGISTER/FAIL)
├── net
│   └── NetworkContext ............ 1.7 (NONE | VELOCITY | BUNGEECORD, server-name, chuyển server)
├── data
│   ├── BackStore ................. quitPoint / deathPoint
│   └── Storage ................... SQLITE (`database.db`, mặc định) · MYSQL (tuỳ chọn)
├── command
│   ├── BackCommand ............... /back (death|quit, cooldown, đếm ngược 3s có chat, tab-complete)
│   └── AdminCommand .............. /spawnjoin reload|setlobby|lobby|info|debug
└── util
    ├── Msg ....................... prefix + màu &, placeholder
    └── Loc ....................... world lookup, safe Y, format toạ độ
```

Không NMS. Không hard-depend plugin nào. Reflection chỉ dùng **tuỳ chọn** để bắt sự kiện của plugin auth.

---

## 1.1 — Join & chết

```
                 ┌─────────────────────────┐
                 │     PlayerJoinEvent     │
                 └────────────┬────────────┘
                              │
              ┌───────────────┴────────────────┐
       lần đầu (!hasPlayedBefore)        đã chơi rồi
              │                                │
   join.first-join: true               join.every-join: true
              └────────────┬───────────────────┘
                           ▼
                  tp / mvtp về LOBBY
                  (delay-ticks, bỏ qua nếu có
                   quyền spawnjoin.bypass.join)
                           │
                    nếu server có auth
                           ▼
                 đứng ở lobby chờ đăng nhập
```

```
Player chết → lưu deathPoint (world,x,y,z,yaw,pitch,time)
   ▼
PlayerRespawnEvent
   ├─ CÓ điểm hồi sinh cá nhân (bed / anchor / setspawn) còn hợp lệ
   │      └──────────────────────►  TÔN TRỌNG, spawn tại đó (không can thiệp)
   └─ KHÔNG có / block đã bị phá (isMissingRespawnBlock)
          └──────────────────────►  respawn tại LOBBY  →  /back về deathPoint
```

---

## 1.2 + 1.3 — Thoát / vào lại và cổng đăng nhập

> **Chốt v3:** auth chạy trên **Velocity limbo**, nên backend không bao giờ nhìn thấy người chơi chưa đăng nhập.
> Cổng 1.3 vì thế "tự đúng": đăng nhập sai → kết nối bị cắt ở proxy → **không có `PlayerJoinEvent`, không có gì bị ghi đè**;
> đăng nhập đúng → vào backend → 1.2 áp dụng bình thường. `login-monitor.location: PROXY` chỉ còn để **audit**.

```
PlayerQuitEvent (Velocity đã xác thực xong từ trước)
   ├─ không ở lobby & back.save-quit-location  → lưu quitPoint (world,x,y,z,yaw,pitch)
   └─ KHÔNG BAO GIỜ có trường hợp "thoát khi chưa đăng nhập" ở backend
         (nếu vẫn gặp: login-monitor.location=PROXY nên vẫn coi là hợp lệ)

PlayerJoinEvent (vào lại)
   ├─ tp về lobby (đây là "nơi đứng sau khi vào")
   ├─ nạp quitPoint → ACTIVE ngay (không cần chờ, vì proxy đã auth)
   └─ người chơi gõ /back → đếm ngược 3s → về đúng chỗ vừa thoát
```

```
Cơ chế /back vẫn KHÔNG tự động teleport khi join (đúng 1.3):
   vào lại  →  đứng ở lobby  →  CHỈ khi gõ /back mới quay lại vị trí cũ
   (nên người chơi "đứng tại nơi đăng nhập cho đến khi" tự gọi /back)
```

```
/back
   ├─ chưa đăng nhập       → "phải đăng nhập trước"
   ├─ cooldown             → báo thời gian còn lại
   ├─ priority DEATH_FIRST → deathPoint trước, rồi quitPoint
   ├─ priority QUIT_FIRST  → quitPoint trước, rồi deathPoint
   ├─ không có gì          → "không có vị trí nào để quay lại"
   └─ có vị trí → ĐẾM NGƯỢC 3s (chat) → teleport
```

## 1.8 — `/back` đếm ngược 3 giây có chat  ***MỚI***

```
Người chơi gõ /back
   │
   ├─ kiểm tra quyền / auth / cooldown / có point không
   ▼
[chat] &eQuay lại sau &f3&e...          (t = 3s)
   │      mỗi giây bắn 1 dòng chat: 3 → 2 → 1
   │
   ├─ người chơi DI CHUYỂN quá move-tolerance  → huỷ: "&cBạn đã di chuyển, huỷ /back"
   ├─ người chơi BỊ ĐÁNH (EntityDamageEvent)   → huỷ: "&cBạn bị tấn công, huỷ /back"
   ├─ người chơi THOÁT / CHẾT / đổi world      → huỷ im lặng, dọn task
   │
   ▼
[chat] &aĐã quay lại vị trí trước đó.  + teleport (theo lobby.teleport-method)
   └─ cooldown bắt đầu tính từ lúc teleport xong
```

Cơ chế: 1 `BukkitRunnable` mỗi 20 tick bắn 1 dòng chat, đếm 3 → 2 → 1 rồi teleport.
`warmup-seconds: 0` = quay lại ngay lập tức (không chat). Có thể chỉnh câu chat, bật/tắt huỷ khi di chuyển / khi bị đánh.
Hai người gõ `/back` liên tiếp cho cùng 1 player → chỉ giữ 1 task (task cũ bị huỷ, không teleport 2 lần).


---

## 1.4 — Config theo từng bản

```
config.yml: config-version: N

N_file < N_plugin
   ├─ 1. backup config-backup-v<N_file>-<time>.yml
   ├─ 2. chuỗi migration v<N_file> → ... → N_plugin
   ├─ 3. deep-merge key mới (giữ giá trị người dùng đã sửa)
   ├─ 4. ghi lại + config-version + header changelog
   └─ 5. log "Đã nâng cấp config v1 → v2"
N_file > N_plugin → cảnh báo, chạy an toàn (không ghi đè)
```

`database.db` lưu điểm chết/thoát ngay bằng SQLite. Khi nâng từ config cũ, `data.yml` được import tự động nếu database mới chưa có dữ liệu.

---

## 1.5 — Mức can thiệp với plugin khác

| | **LOW — ít** | **MEDIUM — vừa (mặc định)** | **MAX — cao nhất** |
|---|---|---|---|
| Priority | `LOWEST` (plugin khác ghi đè được) | `NORMAL` | `HIGHEST` |
| `ignoreCancelled` | `true` | `true` | `false` |
| Ghi đè teleport plugin khác | Không | Chỉ khi plugin khác chưa teleport | Có (kể cả `AsyncPlayerSpawnLocationEvent`) |
| Đăng ký `/back` | Chỉ khi chưa ai có lệnh `back` | Như LOW | Chiếm luôn lệnh `back` |
| Respawn | Chỉ khi **không có** điểm hồi sinh | Theo `respawn.*` | Ép lobby + `setRespawnLocation(force=true)` |
| Ảnh hưởng plugin khác | ~0 | Thấp | Cao |

Luôn tôn trọng `spawnjoin.bypass.join` / `spawnjoin.bypass.respawn`.

---

## 1.6 — Toạ độ lobby & hình thức dịch chuyển

```
lobby:
  world: "lobby"
  x: 0.5  y: 65.0  z: 0.5
  yaw: 0.0  pitch: 0.0
  safe-location: true
  teleport-method: AUTO     # AUTO | VANILLA | ASYNC | COMMAND | SPAWN_EVENT
  command: "mvtp {player} {world}"
```

| Phương thức | Cách chạy | Dùng khi |
|---|---|---|
| `VANILLA` | `player.teleport(loc, PLUGIN)` | mặc định an toàn |
| `ASYNC` | `player.teleportAsync(loc, PLUGIN)` | world nặng, server đông |
| `COMMAND` | console chạy template `{player} {world} {x} {y} {z} {yaw} {pitch}` | Multiverse-Core, Essentials, CMI |
| `SPAWN_EVENT` | bắt `AsyncPlayerSpawnLocationEvent` (config-phase) | MAX, spawn sẵn không "giật" |
| `AUTO` | ASYNC nếu có, không thì VANILLA | mặc định |

`COMMAND` verify sau 5 tick, sai thì fallback API → lệnh hỏng không làm kẹt người chơi.

---

## 1.7 — Mạng proxy (Velocity / BungeeCord) + giám sát login/register  ***MỚI***

### Vì sao phải có mục này

```
                ┌─ lobby (world)  ← SpawnJoin tp về đây khi join
Velocity ──────►│
   (auth limbo) └─ world chơi     ← /back dùng chung 1 kho dữ liệu
        ▲
        └─ đăng nhập / đăng ký ở ĐÂY, sai thì không vào backend
```

Đã chốt: **lobby và world chơi cùng một backend** → SQLite local (`database.db`) là đủ; MySQL vẫn được hỗ trợ nếu cần dùng chung database giữa backend.
Vẫn giữ 2 cơ chế phòng thân của proxy:

1. **`PlayerQuitEvent` bắn cả khi player chuyển server** (nếu sau này bạn tách backend). API 26.2 **không** phân biệt được → dùng cửa sổ thời gian:
   ```
   Quit  → nếu network.proxy != NONE:  chỉ lưu tạm, đánh dấu giờ thoát
           ├─ vào lại trong server-switch-grace-seconds (mặc định 30s)
           │     → coi là CHUYỂN SERVER: giữ nguyên phiên đăng nhập,
           │       KHÔNG coi là login mới, KHÔNG xoá quitPoint
           └─ quá hạn → coi là THOÁT THẬT: chốt quitPoint
   ```
   Với cấu hình hiện tại (1 backend) cửa sổ này gần như không kích hoạt — chỉ tốn 1 phép so sánh.
2. **`network.server-name`** dùng để đối chiếu với tên server trong `velocity.toml`, chỉ để log cho đúng, không ảnh hưởng logic.
   ```
    storage.type: SQLITE → mặc định, lưu tại plugins/SpawnJoin/database.db
    storage.type: MYSQL  → tùy chọn, cấu hình host/port/database/credentials
   ```

### Giám sát login/register (bật/tắt được)

```
login-monitor.enabled: false            ← TẮT hoàn toàn (không bắt sự kiện, không log)
login-monitor.enabled: true
   │
   ├─ location: PROXY    ★ DÙNG CHO BẠN (auth = Velocity limbo)
   │     -> player vào backend coi như ĐÃ đăng nhập (assume-authenticated)
   │     -> không chặn /back, không cần timeout
   │     -> vẫn ghi logins.log dòng "LOGIN (proxy)" + IP + thời gian để audit
   │
   ├─ location: BACKEND  → chỉ dùng khi auth chạy trên server con (để dành)
   │     Cơ chế 2 lớp, tự tụt lớp nếu lớp trên không có:
   │       lớp 1  API/EVENT của plugin auth (reflection, không cần compile dep)
   │                AuthMe LoginEvent · LibreLogin AuthenticatedEvent · nLogin LoginEvent
   │       lớp 2  Giám sát lệnh: /login /l /register /reg /dk
   │                -> chờ recheck-ticks rồi hỏi lại API
   │     (bỏ lớp "đọc mẫu tin nhắn": không bắt được message gửi cho player một cách đáng tin)
   │
   └─ ghi logins.log: thời gian · tên · UUID · IP · LOGIN · nguồn (proxy/command/api)
       timeout-seconds: quá hạn chưa đăng nhập -> KICK | giữ ở lobby | tắt  (chỉ BACKEND)
```

Kết quả dùng chung: `LoginMonitor.isAuthenticated(uuid)` — chính là cổng của 1.3 (chưa login thì `/back` bị chặn, quit khi chưa login thì không lưu).

---

## Config mẫu đầy đủ (hợp đồng — duyệt file này là duyệt toàn bộ tính năng)

```yaml
config-version: 1

intervention:
  level: MEDIUM            # LOW | MEDIUM | MAX

lobby:
  world: "lobby"
  x: 0.5
  y: 65.0
  z: 0.5
  yaw: 0.0
  pitch: 0.0
  safe-location: true
  teleport-method: AUTO    # AUTO | VANILLA | ASYNC | COMMAND | SPAWN_EVENT
  command: "mvtp {player} {world}"

network:                   # 1.7  ***MỚI***
  proxy: VELOCITY          # ★ NONE | VELOCITY | BUNGEECORD  (bạn dùng VELOCITY)
  server-name: "lobby"     # tên khai báo trong velocity.toml / bungee config
  join-teleport-on-this-server: true   # false ở các backend world
  server-switch-grace-seconds: 30      # phân biệt thoát thật vs chuyển server

login-monitor:             # 1.7  ***MỚI***  (bật/tắt giám sát login/reg)
  enabled: true
  location: PROXY          # ★ AUTO | BACKEND | PROXY | NONE  (auth của bạn ở Velocity)
  mode: AUTO               # chỉ dùng khi location: BACKEND
                           # AUTO | AUTHME | LIBRELOGIN | NLOGIN | CMI | COMMAND | EVENT
  event-class: ""          # FQCN khi mode: EVENT
  commands:
    login: [login, l, log]
    register: [register, reg, dk]
  recheck-ticks: 10
  log-to-file: true        # logins.log (audit: ai vào, lúc nào, IP)
  timeout-seconds: 0       # 0 = tắt (không cần khi location: PROXY)
  on-timeout: NONE         # NONE | KICK | KEEP_AT_LOBBY

join:
  first-join: true
  every-join: true
  delay-ticks: 1
  bypass-permission: "spawnjoin.bypass.join"
  first-join-message: "&bChào mừng &f{player}&b đến server!"
  first-join-commands: []

respawn:
  enabled: true
  keep-personal-spawn: true
  missing-block-to-lobby: true
  apply-on-end-portal: false
  bypass-permission: "spawnjoin.bypass.respawn"
  message: "&7Bạn hồi sinh tại &blobby&7. &f/back&7 để về nơi chết."

back:
  enabled: true
  command-name: "back"
  permission: "spawnjoin.back"
  death: true
  quit: true
  priority: DEATH_FIRST            # DEATH_FIRST | QUIT_FIRST
  save-quit-location: true
  require-auth: true               # 1.3
  cooldown-seconds: 0
  warmup-seconds: 3                # 1.8 đếm ngược 3s có chat, 0 = về ngay
  warmup:
    countdown-chat: true           # bắn chat 3 → 2 → 1
    countdown-message: "&eQuay lại vị trí trước sau &f{seconds}s&e..."
    cancel-on-move: true
    move-tolerance: 0.5            # block
    cancel-on-damage: true
    messages:
      success: "&aĐã quay lại vị trí trước đó."
      none: "&cKhông có vị trí nào để quay lại."
      not-logged-in: "&cBạn phải đăng nhập trước khi dùng /back."
      cooldown: "&cChờ &f{seconds}s&c nữa."
      moved: "&cBạn đã di chuyển, huỷ /back."
      damaged: "&cBạn bị tấn công, huỷ /back."
      unsafe: "&cVị trí đó không còn an toàn."

storage:
  type: SQLITE             # ★ database.db; MYSQL nếu muốn dùng database server

messages:
  prefix: "&8[&bSpawnJoin&8]&r "
  no-permission: "&cBạn không có quyền."
  reloaded: "&aĐã nạp lại config (&fv{version}&a)."

debug: false
```

---

## Lệnh & quyền

| Lệnh | Quyền | Việc |
|---|---|---|
| `/back [player]` | `spawnjoin.back` (+ `.others`) | về nơi chết / nơi thoát |
| `/spawnjoin reload` | `spawnjoin.admin` | nạp lại config + migrate |
| `/spawnjoin setlobby` | `spawnjoin.admin` | đặt lobby = vị trí đang đứng |
| `/spawnjoin lobby` | `spawnjoin.admin` | tp thử về lobby |
| `/spawnjoin info` | `spawnjoin.admin` | world, method, level, proxy, auth provider, số point |
| `/spawnjoin debug` | `spawnjoin.admin` | bật/tắt log chi tiết |
| — | `spawnjoin.bypass.join`, `.bypass.respawn` | bỏ qua tp/respawn |

---

## Kế hoạch build & kiểm chứng

```
1. Gradle (Kotlin DSL) toolchain JDK 25, release 25 → jar chạy Java 25+
2. Build ngay tại máy bằng javac + paper-api 26.2.build.135-stable (đã tải)
3. Bật Purpur 26.2 thật (offline-mode, eula, poi/cấu hình mặc định)
   kỳ vọng log: [SpawnJoin] Enabled ... config v1 | MEDIUM | lobby world@0.5/65/0.5
                | proxy VELOCITY | login-monitor PROXY
    kiểm tra: config.yml + database.db + logins.log được sinh, /spawnjoin info|reload,
             /back từ console, không stacktrace, không cảnh báo api-version
4. Giao jar + log thật để bạn cắm vào mạng Velocity của bạn
```

---

## Chốt triển khai theo 3 câu trả lời của bạn

| Câu hỏi | Bạn chọn | Code sẽ làm |
|---|---|---|
| Lobby + world chơi | Cùng 1 server | SQLite `database.db` mặc định; MySQL tùy chọn; lobby là 1 world, tp bằng API/command |
| Auth chạy ở đâu | Velocity (limbo) | `network.proxy: VELOCITY`; `login-monitor.location: PROXY`; `/back` không bị chặn; 1.3 do proxy lo; vẫn ghi `logins.log` |
| `join-teleport-on-this-server` | Giữ option | Luôn `true` với bạn, đổi được nếu sau này tách backend |

**Một hệ quả cần bạn biết:** vì auth nằm ở Velocity, người chơi **đăng nhập sai sẽ không bao giờ vào tới server**,
nên không có chuyện "lưu nhầm vị trí vừa thoát". Tự kiểm chứng bằng `logins.log`: chỉ có dòng `LOGIN | proxy`
cho những kết nối đã xác thực, không có dòng nào từ người chưa đăng nhập.

---

## Chờ bạn duyệt

Sơ đồ này là hợp đồng: duyệt xong mình code đúng từng mục, không thêm bớt tính năng.
Nếu muốn đổi gì (ví dụ thêm "tự về lobby sau X giây", đổi câu chat đếm ngược, đổi tên world lobby),
nói ngay ở bước này để mình sửa sơ đồ trước khi viết code.

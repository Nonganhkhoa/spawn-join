# SpawnJoin — Sơ đồ thiết kế hiện tại

Nền tảng: Paper/Purpur 26.2 · Minecraft 26.2 · Java 25 · dữ liệu mặc định SQLite.

## Luồng chính

```text
PlayerJoinEvent
  ├─ LoginMonitor kiểm tra API plugin xác thực (nếu được bật)
  ├─ ghi audit LOGIN nếu đã xác thực / không có API tương thích
  ├─ nhắc /back nếu có quit point đã lưu
  └─ sau join-delay-ticks, dịch chuyển về tọa độ lobby đã cấu hình

PlayerQuitEvent
  ├─ nếu xác thực và back.quit + back.save-quit-location đang bật:
  │    ├─ server độc lập: luôn lưu vị trí hiện tại, kể cả world lobby
  │    └─ proxy monitor bật: bỏ qua quit do chuyển backend; tùy chọn giữ điểm cũ
  │       nếu thoát thật tại lobby
  ├─ ghi ngay điểm quit vào database.db / MySQL
  └─ dọn tác vụ kiểm tra auth và /back warmup

PlayerDeathEvent → lưu điểm chết nếu back.death bật; nhắc /back sau respawn
PlayerRespawnEvent → giữ điểm giường/anchor hợp lệ hoặc dùng tọa độ lobby
/back → kiểm tra quyền, auth, cooldown; đếm ngược rồi dịch chuyển
```

## Cấu hình mạng và xác thực

- `network.proxy`: `NONE`, `VELOCITY` hoặc `BUNGEECORD`; chọn `NONE` khi server chạy độc lập.
- `network.proxy-monitor.enabled`: công tắc riêng cho giám sát chuyển backend. Mặc định tắt.
- `login-monitor.enabled`: bật/tắt audit đăng nhập vào `logins.log`; không tắt kiểm tra trạng thái auth.
- `login-monitor.auth-plugins.enabled`: công tắc riêng cho việc kiểm tra auth trước `/back` và lưu quit.
- Có bộ dò reflection tùy chọn cho nLogin, nLogin Premium, AuthMe, LibreLogin, LoginSecurity và OpenLogin. Không cần compile dependency vào các plugin này.
- Plugin khác có thể khai báo trong `login-monitor.auth-plugins.other`: tên plugin, API class (nếu cần) và tên method boolean nhận `Player`, `UUID` hoặc tên người chơi.
- Nếu không tìm thấy plugin/API tương thích, SpawnJoin cho qua để tránh khóa người chơi nhầm; server sẽ ghi log trạng thái phát hiện.

## Tọa độ và ngôn ngữ

- `lobby.x/y/z` là tọa độ đích. Với `lobby.safe-location: true`, SpawnJoin giữ nguyên Y nếu hai block tại vị trí đứng đã trống; chỉ tìm lên tối đa 8 block nếu vị trí bị vật cản.
- Bật `lobby.safe-location: false` nếu cần dịch chuyển tuyệt đối đúng tọa độ cấu hình, kể cả khi vị trí không an toàn.
- `language: vi` hoặc `language: en` chọn ngôn ngữ chat. Ghi chú `#` trong file config dùng tiếng Việt; khi chọn `en`, các câu tiếng Anh cấu hình sẵn được dùng.

## Lưu trữ và mã nguồn

- `BackStore` dùng SQLite trong `plugins/SpawnJoin/database.db` hoặc MySQL theo `storage.type`.
- Config phiên bản 3 trở xuống được sao lưu rồi nhập các mặc định mới; dữ liệu `data.yml` cũ được import khi database còn trống.
- `SpawnListener`: join/quit/death/respawn; `LoginMonitor` + `AuthProvider`: proxy/auth/audit; `Teleporter` + `Loc`: dịch chuyển và an toàn tọa độ; `BackCommand`: warmup `/back`.
- GitHub Actions build JAR Java 25 và phát hành patch kế tiếp `v1.0.x` khi push lên `main`; thêm `[skip release]` vào commit để bỏ qua.

# SpawnJoin

Plugin cho **Paper / Purpur 26.2**. Server 26.2 và plugin cần Java 25; plugin được biên dịch thành bytecode Java 25 (`--release 25`). Sơ đồ thiết kế ở `MINDMAP.md`.

## Tính năng

- Chuyển người chơi về lobby khi join lần đầu và các lần tiếp theo (có thể bypass permission).
- Respawn tôn trọng giường/respawn anchor hợp lệ; nếu không có điểm cá nhân hoặc điểm bị phá thì hồi sinh ở lobby.
- `/back` lưu vị trí chết/thoát, có đếm ngược mặc định 3 giây; huỷ khi di chuyển, bị đánh, đổi world, chết hoặc thoát. Server chạy độc lập sẽ luôn lưu điểm thoát, kể cả khi người chơi thoát tại lobby.
- Chế độ can thiệp LOW/MEDIUM/MAX điều khiển priority sự kiện.
- Có thể bật/tắt giám sát chuyển server qua proxy độc lập với kiểm tra trạng thái đăng nhập từ nLogin, nLogin Premium, AuthMe, LibreLogin, LoginSecurity, OpenLogin hoặc plugin tùy chỉnh có API tương thích.
- Chọn ngôn ngữ tin nhắn trong game bằng `language: vi` hoặc `language: en`; chú thích cấu hình viết bằng tiếng Việt.
- Khi vào lại với điểm thoát đã lưu, plugin nhắc người chơi dùng `/back`; sau khi chết cũng hiện hướng dẫn `/back`. Có thể tắt/sửa hai tin nhắn trong `join.quit-back-notice` và `respawn.back-notice`.
- Lưu điểm ngay khi chết/thoát vào `plugins/SpawnJoin/database.db` (SQLite); tùy chọn MySQL; tự import dữ liệu cũ từ `data.yml`.

## Build

```powershell
gradle build
```

Yêu cầu Gradle 9+ và JDK 25 để lấy Paper API 26.2. Bản build mặc định hiện tại là `build/libs/spawn-join-1.0.3.jar`.

## GitHub Releases tự động

Mỗi lần push lên `main`, GitHub Actions build JAR và tạo Release patch tiếp theo `v1.0.x` (bắt đầu từ `v1.0.1`). Có thể bỏ qua release cho một commit bằng cách thêm `[skip release]` vào commit message. Workflow cũng có thể chạy thủ công từ tab Actions.

## Cài đặt và cấu hình

1. Cài JAR vào `plugins/` của backend Paper/Purpur; không cài trên Velocity.
2. Nếu dùng Velocity, bật forwarding an toàn và cấu hình backend theo hướng dẫn Velocity; nếu chạy độc lập thì để `network.proxy: NONE`.
3. Khởi động server, mở `plugins/SpawnJoin/config.yml`.
4. Đặt `lobby.world` thành đúng tên world lobby đã load. Dùng `/spawnjoin setlobby` để lưu tọa độ hiện tại.
5. Mặc định `network.proxy: NONE`, `network.proxy-monitor.enabled: false`, `storage.type: SQLITE`. Nếu dùng proxy, chọn `VELOCITY` hoặc `BUNGEECORD` rồi bật `network.proxy-monitor.enabled`. SQLite tạo `plugins/SpawnJoin/database.db` ngay khi plugin bật.
6. Tọa độ lobby `x/y/z` được giữ nguyên nếu vị trí đã trống. `lobby.safe-location: true` chỉ nâng người chơi lên khi tọa độ bị vật cản; đặt `false` để luôn dùng đúng tọa độ cấu hình. Nếu dùng Multiverse, có thể chọn `lobby.teleport-method: COMMAND`.

Lệnh: `/back`; `/spawnjoin reload|setlobby|lobby|info|debug` (`/sj`). Quyền admin `spawnjoin.admin`; bypass join/respawn lần lượt là `spawnjoin.bypass.join`, `spawnjoin.bypass.respawn`.

## Lưu ý

- `network.proxy-monitor.enabled` chỉ bật giám sát chuyển backend; nó không thay thế kiểm tra auth-plugin. `login-monitor.auth-plugins.enabled` cùng các cờ từng plugin điều khiển kiểm tra trạng thái đăng nhập. API plugin được dò bằng reflection nên SpawnJoin không cần phụ thuộc trực tiếp vào plugin xác thực.
- Nếu plugin xác thực tùy chỉnh có API boolean nhận `Player`, khai báo tên trong `login-monitor.auth-plugins.other.plugin-names`; có thể khai báo thêm class API và danh sách method ở cùng mục. Nếu không phát hiện provider tương thích, SpawnJoin ghi cảnh báo thông tin và cho qua để tránh khóa nhầm người chơi.
- Khi bật proxy monitor, điểm quit được bỏ qua nếu Paper xác nhận người chơi đang được chuyển backend; có thể giữ lại điểm cũ khi người chơi thoát ở lobby bằng `preserve-lobby-quit-location`.
- Chọn `storage.type: SQLITE` (mặc định) hoặc `MYSQL`. Với MySQL, tạo database/user trước rồi chỉnh `storage.mysql.host`, `port`, `database`, `username`, `password` và `use-ssl`. Lưu mật khẩu trong config server an toàn; không commit config có mật khẩu.
- Nếu đang nâng từ bản YAML cũ, config migration đổi `FILE` sang `SQLITE` và tự nhập `data.yml` khi database mới còn trống; giữ bản sao lưu `data.yml` đến khi xác nhận `/back` hoạt động.
- Death/quit được ghi ngay vào database, không đợi autosave hoặc server shutdown. Lobby và world chơi vẫn cần cùng backend để `/back` dùng trực tiếp.
- Lệnh `COMMAND` chạy bằng console; chỉ dùng template đáng tin cậy do quản trị viên cấu hình.
- Nên sao lưu toàn bộ thư mục plugin trước khi nâng phiên bản.

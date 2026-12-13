# SpawnJoin

Plugin cho **Paper / Purpur 26.2**. Server 26.2 và plugin cần Java 25; plugin được biên dịch thành bytecode Java 25 (`--release 25`). Sơ đồ thiết kế ở `MINDMAP.md`.

## Tính năng

- Chuyển người chơi về lobby khi join lần đầu và các lần tiếp theo (có thể bypass permission).
- Respawn tôn trọng giường/respawn anchor hợp lệ; nếu không có điểm cá nhân hoặc điểm bị phá thì hồi sinh ở lobby.
- `/back` lưu vị trí chết/thoát, có đếm ngược mặc định 3 giây; huỷ khi di chuyển, bị đánh, đổi world, chết hoặc thoát.
- Chế độ can thiệp LOW/MEDIUM/MAX điều khiển priority sự kiện.
- Audit đăng nhập theo mô hình đã chốt: auth ở Velocity limbo; backend join coi là xác thực thành công và ghi `LOGIN` vào `logins.log`. Backend không thể biết lần join là đăng nhập hay đăng ký, cũng không thấy các lần xác thực sai bị chặn ở limbo.
- Lưu điểm ngay khi chết/thoát vào `plugins/SpawnJoin/database.db` (SQLite); tùy chọn MySQL; tự import dữ liệu cũ từ `data.yml`.

## Build

```powershell
gradle build
```

Yêu cầu Gradle 9+ và JDK 25 để lấy Paper API 26.2. Bản patch đầu tiên theo chuỗi tự động `1.0.x` là `build/libs/spawn-join-1.0.1.jar`.

## GitHub Releases tự động

Mỗi lần push lên `main`, GitHub Actions build JAR và tạo Release patch tiếp theo `v1.0.x` (bắt đầu từ `v1.0.1`). Có thể bỏ qua release cho một commit bằng cách thêm `[skip release]` vào commit message. Workflow cũng có thể chạy thủ công từ tab Actions.

## Cài đặt và cấu hình

1. Cài JAR vào `plugins/` của backend Paper/Purpur; không cài trên Velocity.
2. Bật forwarding an toàn của Velocity và cấu hình backend theo hướng dẫn Velocity.
3. Khởi động server, mở `plugins/SpawnJoin/config.yml`.
4. Đặt `lobby.world` thành đúng tên world lobby đã load. Dùng `/spawnjoin setlobby` để lưu tọa độ hiện tại.
5. Mặc định `network.proxy: VELOCITY`, `login-monitor.location: PROXY`, `storage.type: SQLITE`. SQLite tạo `plugins/SpawnJoin/database.db` ngay khi plugin bật.
6. Nếu dùng Multiverse, chọn `lobby.teleport-method: COMMAND` và cấu hình lệnh tương ứng; nếu không, `AUTO` dùng Paper API async để giữ đúng tọa độ.

Lệnh: `/back`; `/spawnjoin reload|setlobby|lobby|info|debug` (`/sj`). Quyền admin `spawnjoin.admin`; bypass join/respawn lần lượt là `spawnjoin.bypass.join`, `spawnjoin.bypass.respawn`.

## Lưu ý

- `PROXY` chỉ là chế độ audit/assume-authenticated ở backend; plugin này không cài trong Velocity và không quan sát được lần đăng nhập sai ở limbo. Người chưa xác thực bị proxy giữ lại, nên không phát sinh backend join/quit.
- Chọn `storage.type: SQLITE` (mặc định) hoặc `MYSQL`. Với MySQL, tạo database/user trước rồi chỉnh `storage.mysql.host`, `port`, `database`, `username`, `password` và `use-ssl`. Lưu mật khẩu trong config server an toàn; không commit config có mật khẩu.
- Nếu đang nâng từ bản YAML cũ, config migration đổi `FILE` sang `SQLITE` và tự nhập `data.yml` khi database mới còn trống; giữ bản sao lưu `data.yml` đến khi xác nhận `/back` hoạt động.
- Death/quit được ghi ngay vào database, không đợi autosave hoặc server shutdown. Lobby và world chơi vẫn cần cùng backend để `/back` dùng trực tiếp.
- Lệnh `COMMAND` chạy bằng console; chỉ dùng template đáng tin cậy do quản trị viên cấu hình.
- Nên sao lưu toàn bộ thư mục plugin trước khi nâng phiên bản.

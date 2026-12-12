# KongGuildSky 0.1.0
Guild plugin for Paper 1.21.x / Java 21. Không có Guild Base; không quản lý đảo SkyBlock. PlaceholderAPI tùy chọn.

## Cài đặt
Chạy `mvn clean package` hoặc BUILD.bat. Tắt server, sao lưu plugins/KongGuilds, bỏ JAR cũ, cài target/KongGuildSky-0.1.0.jar. Lần đầu plugin sao chép Guilds, config.yml, messages.yml từ thư mục KongGuilds nếu Guilds mới chưa tồn tại; không xóa dữ liệu cũ. Không tự xóa WorldGuard region, schematic hay hologram cũ trong thế giới. Nếu có dữ liệu trùng, kiểm tra thủ công trước khi mở server.

## Lệnh
/g mở menu; /g create <name>; /g invite <player>; /g accept; /g reject; /g leave; /g disband confirm; /g info; /g donate; /g storage; /g chat [message]. Admin guild.admin: /g admin reload, addexp, addlevel.

Donate: click trái vật phẩm trong túi, chuyển ngay vào kho nếu đủ chỗ. Chỉ item có chỉ số RPG rpgtest dương được nhận. Điểm làm tròn lên theo cả stack. Xin vật phẩm không trừ điểm cho đến khi duyệt; người nhận phải online, có chỗ trống và đủ điểm. Yêu cầu xin hiện lưu RAM, mất khi restart. JSON ghi file tạm rồi thay thế, chưa có giao dịch nguyên tử với inventory. SQLite/MySQL và GUI nâng cao dành cho phase sau. Kiểm thử trên server staging trước khi sử dụng.

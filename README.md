# KongGuildSky 0.2.0
Guild plugin for Paper 1.21.x / Java 21. Không có Guild Base; không quản lý đảo SkyBlock. PlaceholderAPI tùy chọn.

## Cài đặt
Chạy `mvn clean package` hoặc BUILD.bat. Tắt server, sao lưu plugins/KongGuilds, bỏ JAR cũ, cài target/KongGuildSky-0.2.0.jar. Lần đầu plugin sao chép Guilds, config.yml, messages.yml từ thư mục KongGuilds nếu Guilds mới chưa tồn tại; không xóa dữ liệu cũ. Không tự xóa WorldGuard region, schematic hay hologram cũ trong thế giới. Nếu có dữ liệu trùng, kiểm tra thủ công trước khi mở server.

## Lệnh
/g mở menu; /g create <name>; /g invite <player>; /g accept; /g reject; /g leave; /g disband confirm; /g info; /g donate; /g storage; /g chat [message]. Admin guild.admin: /g admin reload, addexp, addlevel.

Donate: click trái vật phẩm trong túi, chuyển ngay vào kho nếu đủ chỗ. Chỉ item có chỉ số RPG rpgtest dương được nhận. Điểm làm tròn lên theo cả stack. Xin vật phẩm không trừ điểm cho đến khi duyệt; người nhận phải online, có chỗ trống và đủ điểm. Yêu cầu xin hiện lưu RAM, mất khi restart. JSON ghi file tạm rồi thay thế, chưa có giao dịch nguyên tử với inventory. SQLite/MySQL và GUI nâng cao dành cho phase sau. Kiểm thử trên server staging trước khi sử dụng.

## Phase 02 – Guild Rank & Permission
/g member <tên> mở GUI chỉnh thành viên có sẵn; /g promote <tên>; /g demote <tên>; /g kick <tên>; /g transfer <tên> confirm. Quyền cấu hình ranks.<rank>.permissions.<action>, tên cấp bậc tùy chỉnh trong Guild Chat; member-limit.default và member-limit.levels.<level> giới hạn thành viên khi mời/chấp nhận. Không kick hoặc thay đổi cấp bậc người cùng/cao hơn; Leader duy nhất, chuyển chủ hạ Leader cũ xuống Co-Leader. Nhật ký JSONL tại audit/membership.jsonl; lastSeen lưu trong JSON thành viên. Không thêm GUI hoặc đổi layout. Quyền upgrade/edit-info dự phòng cho phase sau. Cấu hình mới có mặc định trong resource; server cũ có thể bổ sung các mục vào config.yml. Dữ liệu vẫn JSON, audit không phải transaction nguyên tử.

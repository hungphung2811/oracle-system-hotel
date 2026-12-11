# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Tổng quan

Monorepo minh hoạ đặt phòng khách sạn trên Oracle: `backend/` (Spring Boot 4.2, Java 25, Maven Wrapper), `frontend/` (React 19 + Vite + TypeScript), `database/` (script SQL). Dữ liệu nằm trong workspace APEX trên oracleapex.com. Nơi đó không có JDBC, nên backend gọi REST API ORDS (`database/05_ords_api.sql`) thay vì nối thẳng Oracle. Schema và bài PL/SQL gốc đến từ dự án học Oracle ở `D:\workspace\oracle`.

## Lệnh

Backend (chạy trong `backend/`; trên Windows dùng `mvnw.cmd` nếu không ở Git Bash):

```
./mvnw spring-boot:run                     # cần ORDS_BASE_URL (và client OAuth2) trong backend/.env
./mvnw test                                # test đơn vị, không cần DB
./mvnw test -Dtest=OracleErrorsTest        # một lớp test
./mvnw test -Dtest=OracleErrorsTest#anhXaMaLoiSangHttp
```

Frontend (chạy trong `frontend/`):

```
npm run dev      # cổng 5173, proxy /api sang localhost:8080
npm run lint     # oxlint
npm run build    # tsc -b rồi vite build
```

Cả hệ thống: `docker compose up --build` ở thư mục gốc (cần `.env` gốc có `ORDS_BASE_URL`, `ORDS_CLIENT_ID`, `ORDS_CLIENT_SECRET`, web ở cổng 8081).

## Kiến trúc

- **Nghiệp vụ nằm trong Oracle, không nằm trong Java.** Đặt phòng, đổi trạng thái và thêm dịch vụ đi qua procedure `BOOK_ROOM`, `CHANGE_BOOKING_STATUS`, `ADD_BOOKING_SERVICE` (`database/02_procedures.sql`). Đừng viết lại kiểm tra trùng lịch hay tính tiền bằng Java.
- **Backend không có JDBC/JPA.** Mọi truy cập dữ liệu đi qua module ORDS `hotel` trong `database/05_ords_api.sql`: handler GET là câu SELECT (trả `{"items": [...]}`), handler POST là khối PL/SQL gọi procedure. `ords/OrdsClient` gọi các handler này bằng `RestClient`, JSON hai chiều dạng snake_case khớp tên cột, tự lấy token OAuth2 client credentials (`/oauth/token`). `service/HotelStore` giữ các record tương ứng từng câu SELECT. Đổi cột trong handler thì sửa record cùng lúc. Sửa `05_ords_api.sql` xong phải chạy lại trong APEX (SQL Workshop > SQL Scripts) thì mới có hiệu lực.
- Ngày đi qua ORDS dạng chuỗi `YYYY-MM-DD` (`TO_CHAR`/`TO_DATE` trong handler) để tránh lệch múi giờ. Handler `rooms` lặp lại điều kiện chồng ngày của `BOOK_ROOM` để tính `available`; sửa một bên thì sửa cả hai.
- **Lỗi ORA đi xuyên tới UI.** Procedure ném `RAISE_APPLICATION_ERROR(-200xx, '<câu tiếng Việt>')`. Handler POST bắt lỗi, rollback, trả HTTP 400 với `{"error_code", "error_message"}`. `OrdsClient` đổi thành `OrdsException`, `web/ApiExceptionHandler` dùng `web/OracleErrors` ánh xạ mã sang HTTP status, rồi trả `ProblemDetail` có thêm `oraCode`. Frontend (`src/api.ts`, `ApiError`) hiển thị `oraCode` cùng `detail`. Thêm mã lỗi mới trong procedure thì cập nhật `OracleErrors.status`.
- Chuyển trạng thái booking hợp lệ định nghĩa trong handler `bookings/:id/status` của `05_ords_api.sql` (CHECK_IN: BOOKED→CHECKED_IN, CHECK_OUT: CHECKED_IN→CHECKED_OUT, CANCEL: BOOKED→CANCELLED). `service/BookingAction` chỉ là tên thao tác gửi lên. Procedure chỉ kiểm tra trạng thái nguồn.
- **Handler quản trị** (CRUD danh mục, `users`, `stats/*`) nằm ở khối PL/SQL thứ hai của `05_ords_api.sql`, sinh bằng hai thủ tục cục bộ `write_handler`/`read_handler`. Khối đầu gọi `ORDS.DEFINE_MODULE`, việc này xoá mọi template của module, nên luôn chạy cả file. Không gọi lại `DEFINE_TEMPLATE` cho template đã có ở khối đầu (sẽ xoá handler GET của nó). Handler tạo mới trả `{"id": ...}` (bind `:new_id`). UPDATE/DELETE không chạm dòng nào thì ném ORA-20020 (404). Tên bind trạng thái phòng là `room_status`, tránh trùng tên bind ORDS dành sẵn.
- **Đăng nhập và phân quyền** (`security/`): Spring Security, session cookie, CSRF kiểu `csrf.spa()` (cookie `XSRF-TOKEN`, header `X-XSRF-TOKEN`; `GET /api/auth/csrf` phát cookie vì phản hồi 401 không mang theo nó). Tài khoản đọc qua ORDS `users/login/:username` (bảng `app_users` ở `database/04_admin.sql`), mật khẩu dạng `{bcrypt}` của `DelegatingPasswordEncoder`. Không có tài khoản hay mật khẩu nào trong repo: `security/AdminBootstrap` tạo ADMIN đầu tiên từ `BOOTSTRAP_ADMIN_USERNAME`/`BOOTSTRAP_ADMIN_PASSWORD` nếu tên đó chưa có. Đừng thêm lại dữ liệu mẫu chứa mật khẩu hay mã băm. `AuthController.login` tự lưu `SecurityContext` vào session và bỏ mã băm khỏi principal. `/api/admin/**` cần `ROLE_ADMIN`, còn lại của `/api/**` chỉ cần đăng nhập. Danh sách danh mục cho trang quản trị dùng lại các GET công khai (`/api/room-types`...).
- `OrdsClient` tự tuần tự hoá body thành byte và gửi kèm `Content-Length` (không chunked); đừng chuyển sang `.body(object)`, vì bộ chuyển đổi Jackson đứng đầu sẽ mã hoá `byte[]` thành base64.
- Frontend: `src/api.ts` gắn header CSRF cho mọi request ghi và gọi `setUnauthorizedHandler` khi gặp 401 để quay về màn đăng nhập. Các màn quản trị dựng trên `views/admin/CrudPanel.tsx` (bảng bên trái, form bên phải, giá trị form là chuỗi). Biểu đồ dashboard là SVG tự vẽ, màu dữ liệu `--data` đã qua kiểm tra chroma và tương phản.
- Test `SecurityTest` kiểm tra cookie CSRF chạy với `@DirtiesContext`: `csrf()` của spring-security-test thay repository CSRF trong context dùng chung.
- Backend đọc biến kết nối từ `backend/.env` qua `spring.config.import: optional:file:.env[.properties]` (đường dẫn tính từ thư mục chạy, tức `backend/`).
- Frontend không dùng router hay thư viện state; `App.tsx` chuyển tab giữa ba view trong `src/views/`.

## Đóng gói

`.github/workflows/publish.yml` build mỗi module thành image `ghcr.io/<owner>/hotel-<module>`. Khi push lên `main`, workflow chỉ build module có file đổi; tag `v*` build cả hai. Image frontend là nginx, chuyển `/api` sang biến `BACKEND_URL` (mặc định `http://backend:8080`, khớp tên service trong `docker-compose.yml`).

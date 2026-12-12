# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Tổng quan

Monorepo minh hoạ đặt phòng khách sạn trên Oracle: `backend/` (Spring Boot 4.2, Java 25, Maven Wrapper), `frontend/` (React 19 + Vite + TypeScript), `database/` (script SQL). Backend nối Oracle Database bằng JDBC (`JdbcClient`, driver ojdbc11); schema và procedure nằm trong `database/01..04`. Container Oracle của `docker-compose.yml` dựng schema tự động bằng `database/docker/init-hotel.sh`. Schema và bài PL/SQL gốc đến từ dự án học Oracle ở `D:\workspace\oracle`.

## Lệnh

Backend (chạy trong `backend/`; trên PowerShell/cmd dùng `.\mvnw.cmd` thay `./mvnw`):

```
./mvnw spring-boot:run                     # cần DB_URL, DB_USERNAME, DB_PASSWORD trong backend/.env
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

Cả hệ thống: `docker compose up -d --build` ở thư mục gốc (cần `.env` gốc có `DB_PASSWORD` và `BOOTSTRAP_ADMIN_*`; compose không đọc `backend/.env`; web ở cổng 8081). Dừng bằng `docker compose down`; thêm `-v` sẽ xoá dữ liệu Oracle. Oracle của compose không mở cổng ra máy chủ, nên chạy backend ngoài Docker cần một container Oracle riêng (xem README).

## Kiến trúc

- **Nghiệp vụ nằm trong Oracle, không nằm trong Java.** Đặt phòng, đổi trạng thái và thêm dịch vụ đi qua procedure `BOOK_ROOM`, `CHANGE_BOOKING_STATUS`, `ADD_BOOKING_SERVICE` (`database/02_procedures.sql`). Đừng viết lại kiểm tra trùng lịch hay tính tiền bằng Java.
- **Truy cập dữ liệu bằng JDBC thuần, không JPA.** `service/HotelStore` (nghiệp vụ lễ tân) và `admin/AdminStore` (CRUD danh mục, `app_users`, thống kê) dùng `JdbcClient`; record kết quả khớp tên cột (snake_case sang camelCase). Procedure gọi qua `JdbcTemplate` (`bookRoom` dùng `CallableStatement` có OUT). Đổi cột trong câu SELECT thì sửa record cùng lúc. INSERT lấy khoá tự tăng bằng `GeneratedKeyHolder` với tên cột viết hoa (`"TYPE_ID"`).
- Điều kiện chồng ngày trong `HotelStore.rooms` (cột `available`) lặp lại điều kiện của `BOOK_ROOM`; sửa một bên thì sửa cả hai. Ngày truyền dạng `java.sql.Date`.
- **Lỗi ORA đi xuyên tới UI.** Procedure ném `RAISE_APPLICATION_ERROR(-200xx, '<câu tiếng Việt>')`. Spring bọc thành `DataAccessException`; `web/ApiExceptionHandler.database` tìm `SQLException` gốc (`OracleErrors.sqlException`), ánh xạ mã sang HTTP status bằng `web/OracleErrors`, trả `ProblemDetail` có thêm `oraCode`. Mã ràng buộc (1, 1400, 2290, 2291, 2292) thành 409 với câu tiếng Việt riêng. Lỗi hạ tầng thành 502, không lộ chi tiết. Frontend (`src/api.ts`, `ApiError`) hiển thị `oraCode` cùng `detail`. Thêm mã lỗi mới trong procedure thì cập nhật `OracleErrors.status`. UPDATE/DELETE không chạm dòng nào thì ném `NotFoundException` (404).
- Chuyển trạng thái booking hợp lệ định nghĩa trong `HotelStore.changeStatus` (CHECK_IN: BOOKED→CHECKED_IN, CHECK_OUT: CHECKED_IN→CHECKED_OUT, CANCEL: BOOKED→CANCELLED). Procedure chỉ kiểm tra trạng thái nguồn.
- **Khởi tạo DB trong Docker:** image `gvenzl/oracle-free` chạy file `*.sql` ở `/container-entrypoint-initdb.d` bằng SYS trên CDB gốc, nên bảng sẽ vào sai schema. Vì vậy compose mount `database/` ở `/hotel-sql` và dùng `database/docker/init-hotel.sh` chạy `01..04` bằng `APP_USER` trong PDB. Đừng mount trực tiếp các file `.sql` vào thư mục đó, và `00_tao_user.sql` (có `ACCEPT` tương tác) không dùng trong Docker.
- **Đăng nhập và phân quyền** (`security/`): Spring Security, session cookie, CSRF kiểu `csrf.spa()` (cookie `XSRF-TOKEN`, header `X-XSRF-TOKEN`; `GET /api/auth/csrf` phát cookie vì phản hồi 401 không mang theo nó). Tài khoản đọc từ bảng `app_users` (`database/04_admin.sql`) qua `DbUserDetailsService`/`AdminStore.findLogin`, mật khẩu dạng `{bcrypt}` của `DelegatingPasswordEncoder`. Không có tài khoản hay mật khẩu nào trong repo: `security/AdminBootstrap` tạo ADMIN đầu tiên từ `BOOTSTRAP_ADMIN_USERNAME`/`BOOTSTRAP_ADMIN_PASSWORD` nếu tên đó chưa có. Đừng thêm lại dữ liệu mẫu chứa mật khẩu hay mã băm. `AuthController.login` tự lưu `SecurityContext` vào session và bỏ mã băm khỏi principal. `/api/admin/**` cần `ROLE_ADMIN`, còn lại của `/api/**` chỉ cần đăng nhập. Danh sách danh mục cho trang quản trị dùng lại các GET công khai (`/api/room-types`...).
- Frontend: `src/api.ts` gắn header CSRF cho mọi request ghi và gọi `setUnauthorizedHandler` khi gặp 401 để quay về màn đăng nhập. Các màn quản trị dựng trên `views/admin/CrudPanel.tsx` (bảng bên trái, form bên phải, giá trị form là chuỗi). Biểu đồ dashboard là SVG tự vẽ, màu dữ liệu `--data` đã qua kiểm tra chroma và tương phản.
- Test `SecurityTest` kiểm tra cookie CSRF chạy với `@DirtiesContext`: `csrf()` của spring-security-test thay repository CSRF trong context dùng chung.
- Backend đọc biến kết nối từ `backend/.env` qua `spring.config.import: optional:file:.env[.properties]` (đường dẫn tính từ thư mục chạy, tức `backend/`).
- Frontend không dùng router hay thư viện state; `App.tsx` chuyển tab giữa ba view trong `src/views/`.

## Đóng gói

`.github/workflows/publish.yml` build mỗi module thành image `ghcr.io/<owner>/hotel-<module>`. Khi push lên `main`, workflow chỉ build module có file đổi; tag `v*` build cả hai. Image frontend là nginx, chuyển `/api` sang biến `BACKEND_URL` (mặc định `http://backend:8080`, khớp tên service trong `docker-compose.yml`).

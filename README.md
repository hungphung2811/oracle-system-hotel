# Lễ tân khách sạn: Spring Boot + React trên Oracle

Monorepo minh hoạ hệ thống đặt phòng khách sạn trên Oracle Database. Nghiệp vụ chính (đặt phòng, đổi trạng thái, thêm dịch vụ) nằm trong procedure PL/SQL; backend nối Oracle bằng JDBC rồi đưa lỗi `ORA-200xx` lên giao diện. Người dùng đăng nhập theo hai vai trò: lễ tân dùng màn hình nghiệp vụ, quản trị có thêm trang quản trị (dashboard, danh mục, tài khoản).

| Thư mục | Nội dung |
|---|---|
| `database/` | Script tạo bảng, procedure, dữ liệu mẫu; `docker/` có script khởi tạo cho container Oracle |
| `backend/` | REST API Spring Boot 4.2, Java 25, Maven Wrapper |
| `frontend/` | Giao diện React 19 + Vite + TypeScript |
| `.github/workflows/` | Build và đẩy Docker image lên GitHub Packages (`ghcr.io`) |

## Cơ sở dữ liệu

Cách nhanh nhất là để Docker dựng Oracle (xem phần *Chạy bằng Docker*): container tự tạo user `hotel_admin` và chạy `database/01..04`. Muốn có riêng một Oracle để phát triển, chạy:

```
docker run -d --name hotel-oracle -p 1521:1521 -e ORACLE_PASSWORD=<mật khẩu> -e APP_USER=hotel_admin -e APP_USER_PASSWORD=<mật khẩu> -v "${PWD}/database:/hotel-sql:ro" -v "${PWD}/database/docker/init-hotel.sh:/container-entrypoint-initdb.d/init-hotel.sh:ro" gvenzl/oracle-free:23-slim
```

Lệnh viết trên một dòng để chạy được cả trong PowerShell lẫn bash, ở thư mục gốc của repo. Oracle trong `docker-compose.yml` không mở cổng ra máy chủ, nên chạy backend ngoài Docker cần container riêng này.

Lần đầu mất vài phút; đợi dòng `DATABASE IS READY TO USE!` trong `docker logs`. Mật khẩu chỉ đặt được lần tạo volume đầu tiên.

Tự cài Oracle ở nơi khác thì chạy lần lượt bằng user sở hữu schema (`00_tao_user.sql` tạo user `hotel_admin`, hỏi mật khẩu lúc chạy):

| Script | Nội dung |
|---|---|
| `database/00_tao_user.sql` | Tạo user `hotel_admin` (chạy bằng SYS) |
| `database/01_schema.sql` | Bảng |
| `database/02_procedures.sql` | Procedure nghiệp vụ |
| `database/03_du_lieu_mau.sql` | Dữ liệu mẫu |
| `database/04_admin.sql` | Bảng tài khoản `app_users` (không có tài khoản sẵn) |

## Chạy khi phát triển

Trên PowerShell hoặc cmd, gọi `.\mvnw.cmd` thay cho `./mvnw`.

Backend (cổng 8080). Sao chép `backend/.env.example` thành `backend/.env`, điền `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` cho khớp Oracle ở trên:

```
cd backend
./mvnw spring-boot:run
```

Frontend (cổng 5173). Vite chuyển `/api` sang `localhost:8080`:

```
cd frontend
npm install
npm run dev
```

Kiểm tra:

```
cd backend
./mvnw test
cd ../frontend
npm run lint
npm run build
```

## Đăng nhập và phân quyền

Repo không chứa tài khoản hay mật khẩu nào. Tài khoản quản trị đầu tiên do backend tạo lúc khởi động, từ hai biến trong file env:

```
BOOTSTRAP_ADMIN_USERNAME=<tên đăng nhập>
BOOTSTRAP_ADMIN_PASSWORD=<mật khẩu, ít nhất 8 ký tự>
```

Backend chỉ tạo khi tên đó chưa có, nên lần khởi động sau không ghi đè mật khẩu đã đổi. Đăng nhập được rồi thì xoá `BOOTSTRAP_ADMIN_PASSWORD` khỏi file env, sau đó tạo tài khoản lễ tân ở tab **Tài khoản**.

| Vai trò | Thấy gì |
|---|---|
| Quản trị | Mọi màn hình, gồm nhóm tab Quản trị |
| Lễ tân | Sơ đồ phòng, Đặt phòng, Khách hàng (chỉ thêm) |

- Đăng nhập bằng session cookie của Spring Security, mật khẩu lưu dạng BCrypt trong `app_users`. Mọi `/api/**` cần đăng nhập, `/api/admin/**` cần vai trò quản trị.
- Request ghi phải kèm header `X-XSRF-TOKEN` lấy từ cookie `XSRF-TOKEN` (frontend tự làm). Gọi `GET /api/auth/csrf` để nhận cookie trước khi đăng nhập.
- Khoá tài khoản hoặc đổi vai trò có hiệu lực từ lần đăng nhập sau của người đó. Quản trị không tự khoá hay tự hạ quyền của chính mình được.

Trang quản trị gồm:

| Tab | Chức năng |
|---|---|
| Tổng quan | Công suất phòng hôm nay, doanh thu tháng, khách đến và đi, doanh thu 6 tháng, thống kê theo loại phòng |
| Loại phòng, Phòng, Dịch vụ | Thêm, sửa, xoá. Chuyển phòng sang Bảo trì để ngừng nhận đặt |
| Khách hàng | Thêm, sửa, xoá |
| Tài khoản | Tạo tài khoản, đổi vai trò, khoá, đặt lại mật khẩu |

Xoá bản ghi đang được dùng (loại phòng còn phòng, phòng hoặc khách đã có booking) bị Oracle chặn bằng khoá ngoại, giao diện báo `ORA-02292`.

## Chạy bằng Docker (cả Oracle)

Sao chép `.env.example` ở thư mục gốc thành `.env`, đặt `DB_PASSWORD` và hai biến `BOOTSTRAP_ADMIN_*`. Compose chỉ đọc file `.env` này, không đọc `backend/.env`.

```
docker compose up -d --build
```

Compose chạy ba service: `db` (Oracle Free), `backend`, `frontend`. Lần đầu `db` mất vài phút dựng schema từ `database/01..04`; backend chờ `db` khoẻ rồi mới khởi động. Mở `http://localhost:8081` (đổi bằng `WEB_PORT`), đăng nhập bằng tài khoản ở `BOOTSTRAP_ADMIN_*`. Chỉ frontend mở cổng ra ngoài.

| Việc | Lệnh (chạy ở thư mục gốc) |
|---|---|
| Xem trạng thái | `docker compose ps` |
| Xem log | `docker compose logs -f backend` |
| Chạy lại, giữ dữ liệu | `docker compose restart` |
| Build lại sau khi sửa code | `docker compose up -d --build` |
| Dừng, giữ dữ liệu | `docker compose down` |
| Xoá hết và dựng lại từ đầu | `docker compose down -v` rồi `docker compose up -d --build` |

Dữ liệu nằm trong volume `oracle-data`. `down -v` xoá volume, mất toàn bộ booking và tài khoản. Đổi `DB_PASSWORD` hay `BOOTSTRAP_ADMIN_PASSWORD` sau lần đầu không đổi mật khẩu đã lưu.

### Triển khai lên VPS

- Cấu hình tối thiểu 4 GB RAM, 2 vCPU, 15 GB đĩa trống, kiến trúc x86_64. Cài Docker và Compose plugin.
- Sao chép repo (hoặc chỉ `docker-compose.yml`, thư mục `database/` và `.env`), đặt `DB_PASSWORD` mạnh trong `.env`, rồi `docker compose up -d --build`.
- Đặt HTTPS bằng reverse proxy ở phía trước (Caddy hoặc nginx với Let's Encrypt) trỏ vào cổng `WEB_PORT`. Không mở cổng 1521 ra internet.
- Sao lưu volume `oracle-data` định kỳ, ví dụ `docker run --rm -v oracle-system-be_oracle-data:/d -v "$PWD":/b alpine tar czf /b/oracle-data.tgz -C /d .` khi đã `docker compose stop db`.

## Đẩy lên GitHub Packages

Workflow `.github/workflows/publish.yml` build mỗi module thành một image:

- `ghcr.io/<owner>/hotel-backend`
- `ghcr.io/<owner>/hotel-frontend`

| Sự kiện | Kết quả |
|---|---|
| Push lên `main` | Chỉ build module có file thay đổi, gắn tag `latest` và `sha-<commit>` |
| Push tag `v1.2.3` | Build cả hai module, gắn tag `1.2.3` |
| Chạy tay (Run workflow) | Build cả hai module |

Workflow dùng `GITHUB_TOKEN` có sẵn nên không cần tạo secret. Lần đầu đẩy, package ở chế độ private. Muốn đổi sang public thì vào trang package trên GitHub, mục Package settings.

Dùng image đã đẩy thay vì build tại chỗ:

```
IMAGE_PREFIX=ghcr.io/<owner> docker compose pull
IMAGE_PREFIX=ghcr.io/<owner> docker compose up -d
```

Trên PowerShell, đặt biến trước rồi chạy:

```
$env:IMAGE_PREFIX = "ghcr.io/<owner>"
docker compose pull
docker compose up -d
```

## API

| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `/api/rooms?checkIn=&checkOut=` | Có `available` khi truyền khoảng ngày |
| GET | `/api/room-types`, `/api/services` | Danh mục |
| GET, POST | `/api/customers` | Thêm khách bằng `INSERT` |
| GET | `/api/bookings`, `/api/bookings/{id}` | Chi tiết có danh sách dịch vụ |
| POST | `/api/bookings` | Gọi `BOOK_ROOM` |
| POST | `/api/bookings/{id}/check-in`, `/check-out`, `/cancel` | Gọi `CHANGE_BOOKING_STATUS` |
| POST | `/api/bookings/{id}/services` | Gọi `ADD_BOOKING_SERVICE` |

| POST | `/api/auth/login`, `/api/auth/logout` | Đăng nhập, đăng xuất |
| GET | `/api/auth/me`, `/api/auth/csrf` | Người dùng hiện tại; phát cookie CSRF |
| POST | `/api/auth/password` | Tự đổi mật khẩu |
| GET | `/api/admin/dashboard` | Số liệu tổng quan (chỉ quản trị) |
| POST, PUT, DELETE | `/api/admin/room-types`, `/rooms`, `/services` | Danh mục (chỉ quản trị) |
| PUT, DELETE | `/api/admin/customers/{id}` | Sửa, xoá khách (chỉ quản trị) |
| GET, POST, PUT | `/api/admin/users`, `/api/admin/users/{id}/password` | Tài khoản (chỉ quản trị) |

Lỗi trả về dạng ProblemDetail. Lỗi do procedure gây ra có thêm trường `oraCode`, ví dụ `ORA-20002` khi phòng đã có người đặt.

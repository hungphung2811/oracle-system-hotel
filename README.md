# Lễ tân khách sạn: Spring Boot + React trên Oracle

Monorepo minh hoạ hệ thống đặt phòng khách sạn, dữ liệu nằm trong workspace APEX trên [oracleapex.com](https://oracleapex.com). Nghiệp vụ chính (đặt phòng, đổi trạng thái, thêm dịch vụ) nằm trong procedure PL/SQL. oracleapex.com không mở cổng JDBC, nên backend gọi REST API ORDS do `database/05_ords_api.sql` tạo, rồi đưa lỗi `ORA-200xx` lên giao diện. Người dùng đăng nhập theo hai vai trò: lễ tân dùng màn hình nghiệp vụ, quản trị có thêm trang quản trị (dashboard, danh mục, tài khoản).

| Thư mục | Nội dung |
|---|---|
| `database/` | Script tạo bảng, procedure, dữ liệu mẫu và REST API ORDS |
| `backend/` | REST API Spring Boot 4.2, Java 25, Maven Wrapper |
| `frontend/` | Giao diện React 19 + Vite + TypeScript |
| `.github/workflows/` | Build và đẩy Docker image lên GitHub Packages (`ghcr.io`) |

## Chuẩn bị cơ sở dữ liệu trên oracleapex.com

Đăng nhập workspace, vào **SQL Workshop > SQL Scripts**, tải lên và chạy lần lượt:

| Script | Nội dung |
|---|---|
| `database/01_schema.sql` | Bảng |
| `database/02_procedures.sql` | Procedure nghiệp vụ |
| `database/03_du_lieu_mau.sql` | Dữ liệu mẫu |
| `database/04_admin.sql` | Bảng tài khoản `app_users` (không có tài khoản sẵn) |
| `database/05_ords_api.sql` | REST API ORDS (module `hotel`), privilege và client OAuth2 |

Bỏ qua `00_tao_user.sql`: script này chỉ dùng cho Oracle tự cài, workspace APEX đã có sẵn schema.

Trước khi chạy `05`, mở **SQL Workshop > RESTful Services**. Nếu schema chưa bật REST thì bấm **Register Schema with ORDS**. Ghi lại URL gốc của schema, dạng `https://oracleapex.com/ords/<schema-alias>`.

Câu `SELECT` cuối của `05` in ra `client_id` và `client_secret`. Điền chúng cùng URL gốc vào file env:

```
ORDS_BASE_URL=https://oracleapex.com/ords/<schema-alias>
ORDS_CLIENT_ID=...
ORDS_CLIENT_SECRET=...
```

Đã chạy `05` từ trước? Chạy lại cả file sau khi chạy `04`: khối đầu định nghĩa lại module nên các handler quản trị ở khối sau mới được thêm vào. Khối tạo client OAuth2 sẽ báo trùng tên, bỏ qua được.

Thử API bằng tay:

```
TOKEN=$(curl -s -u "$ORDS_CLIENT_ID:$ORDS_CLIENT_SECRET" -d grant_type=client_credentials "$ORDS_BASE_URL/oauth/token" | jq -r .access_token)
curl -H "Authorization: Bearer $TOKEN" "$ORDS_BASE_URL/hotel/room-types"
```

## Chạy khi phát triển

Backend (cổng 8080). Sao chép `backend/.env.example` thành `backend/.env` rồi điền ba biến `ORDS_*`:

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
cd backend && ./mvnw test
cd frontend && npm run lint && npm run build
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

## Chạy bằng Docker

Sao chép `.env.example` ở thư mục gốc thành `.env` rồi điền ba biến `ORDS_*`.

```
docker compose up --build
```

Mở `http://localhost:8081`.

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
IMAGE_PREFIX=ghcr.io/<owner> docker compose up
```

## API

| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `/api/rooms?checkIn=&checkOut=` | Có `available` khi truyền khoảng ngày |
| GET | `/api/room-types`, `/api/services` | Danh mục |
| GET, POST | `/api/customers` | Thêm khách bằng `INSERT` trong handler ORDS |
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

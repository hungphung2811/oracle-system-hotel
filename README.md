# Lễ tân khách sạn: Spring Boot + React trên Oracle

Monorepo minh hoạ hệ thống đặt phòng khách sạn, dữ liệu nằm trong workspace APEX trên [oracleapex.com](https://oracleapex.com). Nghiệp vụ chính (đặt phòng, đổi trạng thái, thêm dịch vụ) nằm trong procedure PL/SQL. oracleapex.com không mở cổng JDBC, nên backend gọi REST API ORDS do `database/04_ords_api.sql` tạo, rồi đưa lỗi `ORA-200xx` lên giao diện.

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
| `database/04_ords_api.sql` | REST API ORDS (module `hotel`), privilege và client OAuth2 |

Bỏ qua `00_tao_user.sql`: script này chỉ dùng cho Oracle tự cài, workspace APEX đã có sẵn schema.

Trước khi chạy `04`, mở **SQL Workshop > RESTful Services**. Nếu schema chưa bật REST thì bấm **Register Schema with ORDS**. Ghi lại URL gốc của schema, dạng `https://oracleapex.com/ords/<schema-alias>`.

Câu `SELECT` cuối của `04` in ra `client_id` và `client_secret`. Điền chúng cùng URL gốc vào file env:

```
ORDS_BASE_URL=https://oracleapex.com/ords/<schema-alias>
ORDS_CLIENT_ID=...
ORDS_CLIENT_SECRET=...
```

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

Lỗi trả về dạng ProblemDetail. Lỗi do procedure gây ra có thêm trường `oraCode`, ví dụ `ORA-20002` khi phòng đã có người đặt.

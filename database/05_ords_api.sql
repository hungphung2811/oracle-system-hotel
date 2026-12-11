-- REST API qua ORDS cho backend gọi khi DB nằm trên oracleapex.com (không có JDBC).
-- Chạy trong APEX: SQL Workshop > SQL Scripts, sau 01, 02, 03, 04. Chạy lại được (định nghĩa lại module).
-- Schema phải đã bật REST: SQL Workshop > RESTful Services (nút "Register Schema with ORDS" nếu chưa).
--
-- Quy ước:
--   * Ngày gửi và nhận dạng chuỗi 'YYYY-MM-DD' để khỏi lệch múi giờ.
--   * Handler ghi (POST) trả lỗi dạng {"error_code": -20002, "error_message": "ORA-20002: ..."} với HTTP 400.
--   * Mọi URL /hotel/* cần token OAuth2 (privilege hotel.api).
--   * Handler trang quản trị (CRUD danh mục, tài khoản, thống kê) nằm ở khối thứ hai.

BEGIN
  ORDS.DEFINE_MODULE(
    p_module_name    => 'hotel',
    p_base_path      => '/hotel/',
    p_items_per_page => 0,
    p_status         => 'PUBLISHED',
    p_comments       => 'API đặt phòng khách sạn cho backend Spring Boot');

  -- ---------- Danh mục ----------
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'room-types');
  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'room-types',
    p_method         => 'GET',
    p_source_type    => ORDS.source_type_collection_feed,
    p_items_per_page => 0,
    p_source         => q'~
SELECT type_id, type_name, price_per_night, capacity
FROM room_types
ORDER BY type_id~');

  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'services');
  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'services',
    p_method         => 'GET',
    p_source_type    => ORDS.source_type_collection_feed,
    p_items_per_page => 0,
    p_source         => q'~
SELECT service_id, service_name, price
FROM services
ORDER BY service_id~');

  -- available: NULL khi không truyền check_in/check_out; 1/0 khi có. Cùng điều kiện chồng ngày với BOOK_ROOM.
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'rooms');
  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'rooms',
    p_method         => 'GET',
    p_source_type    => ORDS.source_type_collection_feed,
    p_items_per_page => 0,
    p_source         => q'~
SELECT r.room_id, r.room_no, r.floor_no, r.status,
       t.type_id, t.type_name, t.price_per_night, t.capacity,
       CASE
         WHEN :check_in IS NULL OR :check_out IS NULL THEN NULL
         WHEN r.status = 'ACTIVE' AND NOT EXISTS (
           SELECT 1 FROM bookings b
           WHERE b.room_id = r.room_id
             AND b.status IN ('BOOKED', 'CHECKED_IN')
             AND b.check_in < TO_DATE(:check_out, 'YYYY-MM-DD')
             AND b.check_out > TO_DATE(:check_in, 'YYYY-MM-DD')) THEN 1
         ELSE 0
       END AS available
FROM rooms r
JOIN room_types t ON t.type_id = r.type_id
ORDER BY r.room_no~');

  -- ---------- Khách hàng ----------
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'customers');
  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'customers',
    p_method         => 'GET',
    p_source_type    => ORDS.source_type_collection_feed,
    p_items_per_page => 0,
    p_source         => q'~
SELECT customer_id, full_name, phone, id_number, email
FROM customers
ORDER BY customer_id~');

  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'customers',
    p_method         => 'POST',
    p_source_type    => ORDS.source_type_plsql,
    p_source         => q'~
DECLARE
  v_id customers.customer_id%TYPE;
BEGIN
  INSERT INTO customers (full_name, phone, id_number, email)
  VALUES (:full_name, :phone, :id_number, :email)
  RETURNING customer_id INTO v_id;
  :customer_id := v_id;
  :status_code := 201;
EXCEPTION
  WHEN OTHERS THEN
    ROLLBACK;
    :error_code := SQLCODE;
    :error_message := SQLERRM;
    :status_code := 400;
END;~');

  -- ---------- Booking ----------
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'bookings');
  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'bookings',
    p_method         => 'GET',
    p_source_type    => ORDS.source_type_collection_feed,
    p_items_per_page => 0,
    p_source         => q'~
SELECT b.booking_id,
       TO_CHAR(b.check_in, 'YYYY-MM-DD') AS check_in,
       TO_CHAR(b.check_out, 'YYYY-MM-DD') AS check_out,
       b.status, b.total_amount,
       TO_CHAR(b.created_at, 'YYYY-MM-DD"T"HH24:MI:SS') AS created_at,
       c.customer_id, c.full_name, c.phone, c.id_number, c.email,
       r.room_id, r.room_no, r.floor_no, r.status AS room_status,
       t.type_id, t.type_name, t.price_per_night, t.capacity
FROM bookings b
JOIN customers c ON c.customer_id = b.customer_id
JOIN rooms r ON r.room_id = b.room_id
JOIN room_types t ON t.type_id = r.type_id
ORDER BY b.booking_id DESC~');

  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'bookings',
    p_method         => 'POST',
    p_source_type    => ORDS.source_type_plsql,
    p_source         => q'~
DECLARE
  v_id bookings.booking_id%TYPE;
BEGIN
  book_room(
    p_customer_id => TO_NUMBER(:customer_id),
    p_room_id     => TO_NUMBER(:room_id),
    p_check_in    => TO_DATE(:check_in, 'YYYY-MM-DD'),
    p_check_out   => TO_DATE(:check_out, 'YYYY-MM-DD'),
    p_booking_id  => v_id);
  :booking_id := v_id;
  :status_code := 201;
EXCEPTION
  WHEN OTHERS THEN
    ROLLBACK;
    :error_code := SQLCODE;
    :error_message := SQLERRM;
    :status_code := 400;
END;~');

  -- Một booking (404 nếu không có), cùng cột với danh sách.
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'bookings/:id');
  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'bookings/:id',
    p_method         => 'GET',
    p_source_type    => ORDS.source_type_collection_item,
    p_source         => q'~
SELECT b.booking_id,
       TO_CHAR(b.check_in, 'YYYY-MM-DD') AS check_in,
       TO_CHAR(b.check_out, 'YYYY-MM-DD') AS check_out,
       b.status, b.total_amount,
       TO_CHAR(b.created_at, 'YYYY-MM-DD"T"HH24:MI:SS') AS created_at,
       c.customer_id, c.full_name, c.phone, c.id_number, c.email,
       r.room_id, r.room_no, r.floor_no, r.status AS room_status,
       t.type_id, t.type_name, t.price_per_night, t.capacity
FROM bookings b
JOIN customers c ON c.customer_id = b.customer_id
JOIN rooms r ON r.room_id = b.room_id
JOIN room_types t ON t.type_id = r.type_id
WHERE b.booking_id = TO_NUMBER(:id)~');

  -- Đổi trạng thái theo action; bước chuyển hợp lệ do DB quyết định, không nhận from/to tuỳ ý.
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'bookings/:id/status');
  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'bookings/:id/status',
    p_method         => 'POST',
    p_source_type    => ORDS.source_type_plsql,
    p_source         => q'~
DECLARE
  v_from bookings.status%TYPE;
  v_to   bookings.status%TYPE;
BEGIN
  CASE :action
    WHEN 'CHECK_IN'  THEN v_from := 'BOOKED';     v_to := 'CHECKED_IN';
    WHEN 'CHECK_OUT' THEN v_from := 'CHECKED_IN'; v_to := 'CHECKED_OUT';
    WHEN 'CANCEL'    THEN v_from := 'BOOKED';     v_to := 'CANCELLED';
    ELSE RAISE_APPLICATION_ERROR(-20013, 'Thao tác không hợp lệ: ' || :action);
  END CASE;
  change_booking_status(TO_NUMBER(:id), v_from, v_to);
EXCEPTION
  WHEN OTHERS THEN
    ROLLBACK;
    :error_code := SQLCODE;
    :error_message := SQLERRM;
    :status_code := 400;
END;~');

  -- Dịch vụ của một booking: GET để xem, POST để thêm.
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'bookings/:id/services');
  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'bookings/:id/services',
    p_method         => 'GET',
    p_source_type    => ORDS.source_type_collection_feed,
    p_items_per_page => 0,
    p_source         => q'~
SELECT s.service_id, s.service_name, s.price, x.quantity
FROM booking_services x
JOIN services s ON s.service_id = x.service_id
WHERE x.booking_id = TO_NUMBER(:id)
ORDER BY s.service_id~');

  ORDS.DEFINE_HANDLER(
    p_module_name    => 'hotel',
    p_pattern        => 'bookings/:id/services',
    p_method         => 'POST',
    p_source_type    => ORDS.source_type_plsql,
    p_source         => q'~
BEGIN
  add_booking_service(TO_NUMBER(:id), TO_NUMBER(:service_id), TO_NUMBER(:quantity));
EXCEPTION
  WHEN OTHERS THEN
    ROLLBACK;
    :error_code := SQLCODE;
    :error_message := SQLERRM;
    :status_code := 400;
END;~');

  -- ---------- Tham số trả về của handler ghi ----------
  -- OUT/RESPONSE: ORDS gom các tham số này thành body JSON của response.
  FOR h IN (
    SELECT 'customers' AS pattern, 'customer_id' AS out_name FROM dual UNION ALL
    SELECT 'bookings', 'booking_id' FROM dual UNION ALL
    SELECT 'bookings/:id/status', NULL FROM dual UNION ALL
    SELECT 'bookings/:id/services', NULL FROM dual
  ) LOOP
    IF h.out_name IS NOT NULL THEN
      ORDS.DEFINE_PARAMETER(
        p_module_name => 'hotel', p_pattern => h.pattern, p_method => 'POST',
        p_name => h.out_name, p_bind_variable_name => h.out_name,
        p_source_type => 'RESPONSE', p_param_type => 'INT', p_access_method => 'OUT');
    END IF;
    ORDS.DEFINE_PARAMETER(
      p_module_name => 'hotel', p_pattern => h.pattern, p_method => 'POST',
      p_name => 'error_code', p_bind_variable_name => 'error_code',
      p_source_type => 'RESPONSE', p_param_type => 'INT', p_access_method => 'OUT');
    ORDS.DEFINE_PARAMETER(
      p_module_name => 'hotel', p_pattern => h.pattern, p_method => 'POST',
      p_name => 'error_message', p_bind_variable_name => 'error_message',
      p_source_type => 'RESPONSE', p_param_type => 'STRING', p_access_method => 'OUT');
  END LOOP;

  -- ---------- Bảo vệ bằng OAuth2 ----------
  BEGIN
    ORDS.CREATE_ROLE(p_role_name => 'hotel_api');
  EXCEPTION
    WHEN OTHERS THEN NULL; -- role đã có khi chạy lại script
  END;
  ORDS.DEFINE_PRIVILEGE(
    p_privilege_name => 'hotel.api',
    p_roles          => owa.vc_arr(1 => 'hotel_api'),
    p_patterns       => owa.vc_arr(1 => '/hotel/*'),
    p_modules        => owa.vc_arr(1 => 'hotel'),
    p_label          => 'Hotel API',
    p_description    => 'Quyền gọi API khách sạn');

  COMMIT;
END;
/

-- ---------- Trang quản trị ----------
-- Thêm handler vào module "hotel" vừa định nghĩa ở khối trên (nên luôn chạy cả file từ đầu).
-- Handler ghi trả {"id": ...} khi tạo mới, lỗi dạng {"error_code", "error_message"} với HTTP 400 như phần trên.
-- Sửa hoặc xoá bản ghi không tồn tại: ORA-20020.
DECLARE
  -- Báo ORA-20020 khi lệnh UPDATE/DELETE ngay trước không chạm dòng nào.
  c_not_found CONSTANT VARCHAR2(200) :=
    CHR(10) || 'IF SQL%ROWCOUNT = 0 THEN RAISE_APPLICATION_ERROR(-20020, ''Không tìm thấy bản ghi''); END IF;';

  -- Handler PL/SQL: bọc thân lệnh bằng khối bắt lỗi chung và khai báo tham số trả về.
  PROCEDURE write_handler(p_pattern VARCHAR2, p_method VARCHAR2, p_body VARCHAR2, p_returns_id BOOLEAN DEFAULT FALSE) IS
  BEGIN
    ORDS.DEFINE_HANDLER(
      p_module_name => 'hotel',
      p_pattern     => p_pattern,
      p_method      => p_method,
      p_source_type => ORDS.source_type_plsql,
      p_source      => 'BEGIN' || CHR(10) || p_body || CHR(10) ||
                       'EXCEPTION' || CHR(10) ||
                       '  WHEN OTHERS THEN' || CHR(10) ||
                       '    ROLLBACK;' || CHR(10) ||
                       '    :error_code := SQLCODE;' || CHR(10) ||
                       '    :error_message := SQLERRM;' || CHR(10) ||
                       '    :status_code := 400;' || CHR(10) ||
                       'END;');
    IF p_returns_id THEN
      ORDS.DEFINE_PARAMETER(
        p_module_name => 'hotel', p_pattern => p_pattern, p_method => p_method,
        p_name => 'id', p_bind_variable_name => 'new_id',
        p_source_type => 'RESPONSE', p_param_type => 'INT', p_access_method => 'OUT');
    END IF;
    ORDS.DEFINE_PARAMETER(
      p_module_name => 'hotel', p_pattern => p_pattern, p_method => p_method,
      p_name => 'error_code', p_bind_variable_name => 'error_code',
      p_source_type => 'RESPONSE', p_param_type => 'INT', p_access_method => 'OUT');
    ORDS.DEFINE_PARAMETER(
      p_module_name => 'hotel', p_pattern => p_pattern, p_method => p_method,
      p_name => 'error_message', p_bind_variable_name => 'error_message',
      p_source_type => 'RESPONSE', p_param_type => 'STRING', p_access_method => 'OUT');
  END;

  PROCEDURE read_handler(p_pattern VARCHAR2, p_query VARCHAR2, p_single BOOLEAN DEFAULT FALSE) IS
  BEGIN
    ORDS.DEFINE_HANDLER(
      p_module_name    => 'hotel',
      p_pattern        => p_pattern,
      p_method         => 'GET',
      p_source_type    => CASE WHEN p_single THEN ORDS.source_type_collection_item
                               ELSE ORDS.source_type_collection_feed END,
      p_items_per_page => 0,
      p_source         => p_query);
  END;

BEGIN
  -- Loại phòng
  write_handler('room-types', 'POST', q'~
  INSERT INTO room_types (type_name, price_per_night, capacity)
  VALUES (:type_name, TO_NUMBER(:price_per_night), TO_NUMBER(:capacity))
  RETURNING type_id INTO :new_id;
  :status_code := 201;~', TRUE);
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'room-types/:id');
  write_handler('room-types/:id', 'PUT', q'~
  UPDATE room_types
  SET type_name = :type_name,
      price_per_night = TO_NUMBER(:price_per_night),
      capacity = TO_NUMBER(:capacity)
  WHERE type_id = TO_NUMBER(:id);~' || c_not_found);
  write_handler('room-types/:id', 'DELETE', q'~
  DELETE FROM room_types WHERE type_id = TO_NUMBER(:id);~' || c_not_found);

  -- Phòng (trạng thái gửi lên là room_status)
  write_handler('rooms', 'POST', q'~
  INSERT INTO rooms (room_no, type_id, floor_no, status)
  VALUES (:room_no, TO_NUMBER(:type_id), TO_NUMBER(:floor_no), NVL(:room_status, 'ACTIVE'))
  RETURNING room_id INTO :new_id;
  :status_code := 201;~', TRUE);
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'rooms/:id');
  write_handler('rooms/:id', 'PUT', q'~
  UPDATE rooms
  SET room_no = :room_no,
      type_id = TO_NUMBER(:type_id),
      floor_no = TO_NUMBER(:floor_no),
      status = :room_status
  WHERE room_id = TO_NUMBER(:id);~' || c_not_found);
  write_handler('rooms/:id', 'DELETE', q'~
  DELETE FROM rooms WHERE room_id = TO_NUMBER(:id);~' || c_not_found);

  -- Dịch vụ
  write_handler('services', 'POST', q'~
  INSERT INTO services (service_name, price)
  VALUES (:service_name, TO_NUMBER(:price))
  RETURNING service_id INTO :new_id;
  :status_code := 201;~', TRUE);
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'services/:id');
  write_handler('services/:id', 'PUT', q'~
  UPDATE services
  SET service_name = :service_name,
      price = TO_NUMBER(:price)
  WHERE service_id = TO_NUMBER(:id);~' || c_not_found);
  write_handler('services/:id', 'DELETE', q'~
  DELETE FROM services WHERE service_id = TO_NUMBER(:id);~' || c_not_found);

  -- Khách hàng (thêm mới nằm ở khối trên)
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'customers/:id');
  write_handler('customers/:id', 'PUT', q'~
  UPDATE customers
  SET full_name = :full_name,
      phone = :phone,
      id_number = :id_number,
      email = :email
  WHERE customer_id = TO_NUMBER(:id);~' || c_not_found);
  write_handler('customers/:id', 'DELETE', q'~
  DELETE FROM customers WHERE customer_id = TO_NUMBER(:id);~' || c_not_found);

  -- Tài khoản. Danh sách không trả password_hash; chỉ handler đăng nhập mới trả.
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'users');
  read_handler('users', q'~
SELECT user_id, username, full_name, role, active,
       TO_CHAR(created_at, 'YYYY-MM-DD"T"HH24:MI:SS') AS created_at
FROM app_users
ORDER BY user_id~');
  write_handler('users', 'POST', q'~
  INSERT INTO app_users (username, full_name, password_hash, role, active)
  VALUES (LOWER(:username), :full_name, :password_hash, :role, NVL(:active, 'Y'))
  RETURNING user_id INTO :new_id;
  :status_code := 201;~', TRUE);
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'users/:id');
  write_handler('users/:id', 'PUT', q'~
  UPDATE app_users
  SET full_name = :full_name,
      role = :role,
      active = :active
  WHERE user_id = TO_NUMBER(:id);~' || c_not_found);
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'users/:id/password');
  write_handler('users/:id/password', 'PUT', q'~
  UPDATE app_users
  SET password_hash = :password_hash
  WHERE user_id = TO_NUMBER(:id);~' || c_not_found);
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'users/login/:username');
  read_handler('users/login/:username', q'~
SELECT user_id, username, full_name, role, active, password_hash
FROM app_users
WHERE username = LOWER(:username)~', TRUE);

  -- Thống kê cho dashboard
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'stats/summary');
  read_handler('stats/summary', q'~
SELECT
  (SELECT COUNT(*) FROM rooms) AS rooms_total,
  (SELECT COUNT(*) FROM rooms WHERE status = 'MAINTENANCE') AS rooms_maintenance,
  (SELECT COUNT(DISTINCT room_id) FROM bookings
    WHERE status IN ('BOOKED', 'CHECKED_IN')
      AND check_in <= TRUNC(SYSDATE) AND check_out > TRUNC(SYSDATE)) AS rooms_occupied_today,
  (SELECT COUNT(*) FROM bookings WHERE status = 'BOOKED' AND check_in = TRUNC(SYSDATE)) AS arrivals_today,
  (SELECT COUNT(*) FROM bookings WHERE status = 'CHECKED_IN' AND check_out = TRUNC(SYSDATE)) AS departures_today,
  (SELECT COUNT(*) FROM bookings WHERE status = 'BOOKED') AS bookings_booked,
  (SELECT COUNT(*) FROM bookings WHERE status = 'CHECKED_IN') AS bookings_checked_in,
  (SELECT COUNT(*) FROM customers) AS customers_total,
  (SELECT NVL(SUM(total_amount), 0) FROM bookings
    WHERE status = 'CHECKED_OUT' AND check_out >= TRUNC(SYSDATE, 'MM')) AS revenue_this_month
FROM dual~', TRUE);

  -- Doanh thu 6 tháng gần nhất, ghi nhận theo ngày trả phòng của booking CHECKED_OUT. Tháng không có vẫn hiện 0.
  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'stats/revenue');
  read_handler('stats/revenue', q'~
WITH m AS (
  SELECT ADD_MONTHS(TRUNC(SYSDATE, 'MM'), 1 - LEVEL) AS month_start
  FROM dual CONNECT BY LEVEL <= 6)
SELECT TO_CHAR(m.month_start, 'YYYY-MM') AS month,
       NVL(SUM(b.total_amount), 0) AS revenue,
       COUNT(b.booking_id) AS bookings
FROM m
LEFT JOIN bookings b
  ON b.status = 'CHECKED_OUT'
 AND b.check_out >= m.month_start
 AND b.check_out < ADD_MONTHS(m.month_start, 1)
GROUP BY m.month_start
ORDER BY m.month_start~');

  ORDS.DEFINE_TEMPLATE(p_module_name => 'hotel', p_pattern => 'stats/room-types');
  read_handler('stats/room-types', q'~
SELECT t.type_id, t.type_name,
       COUNT(DISTINCT r.room_id) AS rooms,
       COUNT(b.booking_id) AS bookings,
       NVL(SUM(CASE WHEN b.status = 'CHECKED_OUT' THEN b.total_amount END), 0) AS revenue
FROM room_types t
LEFT JOIN rooms r ON r.type_id = t.type_id
LEFT JOIN bookings b ON b.room_id = r.room_id AND b.status <> 'CANCELLED'
GROUP BY t.type_id, t.type_name
ORDER BY revenue DESC, t.type_id~');

  COMMIT;
END;
/

-- Tạo client OAuth2 cho backend (chạy một lần; chạy lại sẽ báo trùng tên, bỏ qua được).
BEGIN
  OAUTH.CREATE_CLIENT(
    p_name            => 'hotel-backend',
    p_grant_type      => 'client_credentials',
    p_owner           => 'hotel',
    p_description     => 'Backend Spring Boot',
    p_support_email   => 'admin@example.com',
    p_privilege_names => 'hotel.api');
  OAUTH.GRANT_CLIENT_ROLE(p_client_name => 'hotel-backend', p_role_name => 'hotel_api');
  COMMIT;
END;
/

-- Lấy client_id và client_secret để điền vào backend/.env (ORDS_CLIENT_ID, ORDS_CLIENT_SECRET).
SELECT name, client_id, client_secret FROM user_ords_clients WHERE name = 'hotel-backend';

-- REST API qua ORDS cho backend gọi khi DB nằm trên oracleapex.com (không có JDBC).
-- Chạy trong APEX: SQL Workshop > SQL Scripts, sau 01, 02, 03. Chạy lại được (định nghĩa lại module).
-- Schema phải đã bật REST: SQL Workshop > RESTful Services (nút "Register Schema with ORDS" nếu chưa).
--
-- Quy ước:
--   * Ngày gửi và nhận dạng chuỗi 'YYYY-MM-DD' để khỏi lệch múi giờ.
--   * Handler ghi (POST) trả lỗi dạng {"error_code": -20002, "error_message": "ORA-20002: ..."} với HTTP 400.
--   * Mọi URL /hotel/* cần token OAuth2 (privilege hotel.api).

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

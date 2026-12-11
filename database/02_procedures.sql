-- Procedure nghiệp vụ. Chạy bằng user hotel_admin sau 01_schema.sql.
-- Lấy nguyên văn từ ALL_SOURCE của schema HOTEL_ADMIN đang chạy.

CREATE OR REPLACE PROCEDURE book_room (
  p_customer_id IN  NUMBER,
  p_room_id	IN  NUMBER,
  p_check_in	IN  DATE,
  p_check_out	IN  DATE,
  p_booking_id	OUT NUMBER
) AS
  v_type_id	 rooms.type_id%TYPE;
  v_price	 room_types.price_per_night%TYPE;
  v_conflicts	 NUMBER;
  e_no_customer  EXCEPTION;
  PRAGMA EXCEPTION_INIT(e_no_customer, -2291);
BEGIN
  IF p_check_in IS NULL OR p_check_out IS NULL
     OR p_check_out <= p_check_in THEN
    RAISE_APPLICATION_ERROR(-20001,
      'Ngày trả phòng phải sau ngày nhận phòng');
  END IF;
  IF p_check_in < TRUNC(SYSDATE) THEN
    RAISE_APPLICATION_ERROR(-20006, 'Không đặt phòng trong quá khứ');
  END IF;
  SELECT type_id INTO v_type_id
  FROM rooms
  WHERE room_id = p_room_id AND status = 'ACTIVE'
  FOR UPDATE WAIT 5;
  SELECT COUNT(*) INTO v_conflicts
  FROM bookings
  WHERE room_id = p_room_id
    AND status IN ('BOOKED', 'CHECKED_IN')
    AND p_check_in < check_out
    AND p_check_out > check_in;
  IF v_conflicts > 0 THEN
    RAISE_APPLICATION_ERROR(-20002,
      'Phòng đã có người đặt trong khoảng ngày này');
  END IF;
  SELECT price_per_night INTO v_price
  FROM room_types
  WHERE type_id = v_type_id;
  INSERT INTO bookings (customer_id, room_id, check_in, check_out,
			status, total_amount)
  VALUES (p_customer_id, p_room_id, p_check_in, p_check_out,
	  'BOOKED', (p_check_out - p_check_in) * v_price)
  RETURNING booking_id INTO p_booking_id;
EXCEPTION
  WHEN NO_DATA_FOUND THEN
    RAISE_APPLICATION_ERROR(-20003,
      'Phòng không tồn tại hoặc đang bảo trì');
  WHEN e_no_customer THEN
    RAISE_APPLICATION_ERROR(-20005, 'Khách hàng không tồn tại');
  WHEN OTHERS THEN
    IF SQLCODE IN (-54, -30006, -40097) THEN
      RAISE_APPLICATION_ERROR(-20004,
        'Phòng đang được người khác đặt, vui lòng thử lại');
    ELSE
      RAISE;
    END IF;
END book_room;
/

CREATE OR REPLACE PROCEDURE change_booking_status (
  p_booking_id	IN NUMBER,
  p_from_status IN VARCHAR2,
  p_to_status	IN VARCHAR2
) AS
BEGIN
  UPDATE bookings
  SET status = p_to_status
  WHERE booking_id = p_booking_id
    AND status = p_from_status;
  IF SQL%ROWCOUNT = 0 THEN
    RAISE_APPLICATION_ERROR(-20010,
      'Booking không ở trạng thái ' || p_from_status);
  END IF;
END change_booking_status;
/

CREATE OR REPLACE PROCEDURE add_booking_service (
  p_booking_id IN NUMBER,
  p_service_id IN NUMBER,
  p_quantity   IN NUMBER
) AS
  v_status bookings.status%TYPE;
BEGIN
  SELECT status INTO v_status
  FROM bookings
  WHERE booking_id = p_booking_id
  FOR UPDATE;
  IF v_status NOT IN ('BOOKED', 'CHECKED_IN') THEN
    RAISE_APPLICATION_ERROR(-20011,
      'Chỉ thêm dịch vụ cho booking đang hiệu lực');
  END IF;
  MERGE INTO booking_services bs
  USING (SELECT p_booking_id AS booking_id,
		p_service_id AS service_id
	 FROM dual) src
  ON (bs.booking_id = src.booking_id
      AND bs.service_id = src.service_id)
  WHEN MATCHED THEN
    UPDATE SET bs.quantity = bs.quantity + p_quantity
  WHEN NOT MATCHED THEN
    INSERT (booking_id, service_id, quantity)
    VALUES (p_booking_id, p_service_id, p_quantity);
  UPDATE bookings b
  SET total_amount =
	(SELECT (b.check_out - b.check_in) * t.price_per_night
	 FROM rooms r
	 JOIN room_types t ON t.type_id = r.type_id
	 WHERE r.room_id = b.room_id)
      + NVL((SELECT SUM(x.quantity * s.price)
	     FROM booking_services x
	     JOIN services s ON s.service_id = x.service_id
	     WHERE x.booking_id = b.booking_id), 0)
  WHERE b.booking_id = p_booking_id;
EXCEPTION
  WHEN NO_DATA_FOUND THEN
    RAISE_APPLICATION_ERROR(-20012, 'Booking không tồn tại');
END add_booking_service;
/


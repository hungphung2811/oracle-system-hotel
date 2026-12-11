-- Dữ liệu mẫu. Chạy bằng user hotel_admin sau 01 và 02.

INSERT INTO room_types (type_id, type_name, price_per_night, capacity)
VALUES (1, 'Standard', 450000, 2);
INSERT INTO room_types (type_id, type_name, price_per_night, capacity)
VALUES (2, 'Superior', 600000, 2);
INSERT INTO room_types (type_id, type_name, price_per_night, capacity)
VALUES (3, 'Deluxe', 850000, 3);
INSERT INTO room_types (type_id, type_name, price_per_night, capacity)
VALUES (4, 'Family', 1200000, 4);
INSERT INTO room_types (type_id, type_name, price_per_night, capacity)
VALUES (5, 'Suite', 2000000, 4);

INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (1, '101', 1, 1, 'ACTIVE');
INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (2, '102', 1, 1, 'ACTIVE');
INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (3, '201', 2, 2, 'ACTIVE');
INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (4, '202', 2, 2, 'ACTIVE');
INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (5, '203', 3, 2, 'ACTIVE');
INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (6, '301', 3, 3, 'ACTIVE');
INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (7, '302', 4, 3, 'ACTIVE');
INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (8, '303', 4, 3, 'ACTIVE');
INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (9, '401', 5, 4, 'ACTIVE');
INSERT INTO rooms (room_id, room_no, type_id, floor_no, status)
VALUES (10, '402', 5, 4, 'MAINTENANCE');

INSERT INTO customers (customer_id, full_name, phone, id_number, email)
VALUES (1, 'Nguyễn Văn An', '0901000001', '001099000001',
        'an.nguyen@example.com');
INSERT INTO customers (customer_id, full_name, phone, id_number, email)
VALUES (2, 'Trần Thị Bình', '0901000002', '001099000002',
        'binh.tran@example.com');
INSERT INTO customers (customer_id, full_name, phone, id_number, email)
VALUES (3, 'Lê Hoàng Cường', '0901000003', '001099000003',
        'cuong.le@example.com');
INSERT INTO customers (customer_id, full_name, phone, id_number, email)
VALUES (4, 'Phạm Thu Dung', '0901000004', '001099000004',
        'dung.pham@example.com');
INSERT INTO customers (customer_id, full_name, phone, id_number, email)
VALUES (5, 'Hoàng Minh Đức', '0901000005', '001099000005',
        'duc.hoang@example.com');
INSERT INTO customers (customer_id, full_name, phone, id_number, email)
VALUES (6, 'Vũ Thị Hà', '0901000006', '001099000006',
        'ha.vu@example.com');
INSERT INTO customers (customer_id, full_name, phone, id_number, email)
VALUES (7, 'Đặng Quốc Huy', '0901000007', '001099000007',
        'huy.dang@example.com');
INSERT INTO customers (customer_id, full_name, phone, id_number, email)
VALUES (8, 'Bùi Ngọc Lan', '0901000008', '001099000008',
        'lan.bui@example.com');

INSERT INTO services (service_id, service_name, price)
VALUES (1, 'Ăn sáng', 120000);
INSERT INTO services (service_id, service_name, price)
VALUES (2, 'Giặt ủi', 60000);
INSERT INTO services (service_id, service_name, price)
VALUES (3, 'Đưa đón sân bay', 250000);
INSERT INTO services (service_id, service_name, price)
VALUES (4, 'Thuê xe máy', 150000);
INSERT INTO services (service_id, service_name, price)
VALUES (5, 'Massage', 400000);
INSERT INTO services (service_id, service_name, price)
VALUES (6, 'Nước uống minibar', 80000);

INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (1, 1, 1, DATE '2026-10-10', DATE '2026-10-12', 'CHECKED_OUT');
INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (2, 2, 3, DATE '2026-10-12', DATE '2026-10-15', 'CHECKED_OUT');
INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (3, 3, 5, DATE '2026-10-20', DATE '2026-10-23', 'CHECKED_OUT');
INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (4, 4, 7, DATE '2026-10-25', DATE '2026-10-28', 'CHECKED_OUT');
INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (5, 1, 9, DATE '2026-11-04', DATE '2026-11-08', 'CHECKED_IN');
INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (6, 5, 2, DATE '2026-11-05', DATE '2026-11-07', 'CHECKED_IN');
INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (7, 6, 4, DATE '2026-11-10', DATE '2026-11-12', 'BOOKED');
INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (8, 7, 6, DATE '2026-11-15', DATE '2026-11-18', 'BOOKED');
INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (9, 2, 5, DATE '2026-11-20', DATE '2026-11-22', 'BOOKED');
INSERT INTO bookings (booking_id, customer_id, room_id,
                      check_in, check_out, status)
VALUES (10, 8, 1, DATE '2026-10-28', DATE '2026-10-30', 'CANCELLED');

INSERT INTO booking_services (booking_id, service_id, quantity)
VALUES (1, 1, 2);
INSERT INTO booking_services (booking_id, service_id, quantity)
VALUES (1, 2, 1);
INSERT INTO booking_services (booking_id, service_id, quantity)
VALUES (2, 3, 1);
INSERT INTO booking_services (booking_id, service_id, quantity)
VALUES (3, 1, 3);
INSERT INTO booking_services (booking_id, service_id, quantity)
VALUES (4, 5, 1);
INSERT INTO booking_services (booking_id, service_id, quantity)
VALUES (5, 1, 4);
INSERT INTO booking_services (booking_id, service_id, quantity)
VALUES (5, 6, 2);
INSERT INTO booking_services (booking_id, service_id, quantity)
VALUES (6, 2, 2);

UPDATE bookings b
SET total_amount =
      (b.check_out - b.check_in) *
      (SELECT t.price_per_night
       FROM rooms r
       JOIN room_types t ON t.type_id = r.type_id
       WHERE r.room_id = b.room_id)
    + NVL((SELECT SUM(bs.quantity * s.price)
           FROM booking_services bs
           JOIN services s ON s.service_id = bs.service_id
           WHERE bs.booking_id = b.booking_id), 0)
WHERE b.status <> 'CANCELLED';

COMMIT;

SELECT 'ROOM_TYPES' AS table_name, COUNT(*) AS total FROM room_types
UNION ALL SELECT 'ROOMS', COUNT(*) FROM rooms
UNION ALL SELECT 'CUSTOMERS', COUNT(*) FROM customers
UNION ALL SELECT 'SERVICES', COUNT(*) FROM services
UNION ALL SELECT 'BOOKINGS', COUNT(*) FROM bookings
UNION ALL SELECT 'BOOKING_SERVICES', COUNT(*) FROM booking_services;

SELECT booking_id, room_id, check_in, check_out, status, total_amount
FROM bookings
ORDER BY booking_id;

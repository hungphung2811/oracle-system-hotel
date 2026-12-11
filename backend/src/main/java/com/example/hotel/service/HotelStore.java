package com.example.hotel.service;

import java.sql.CallableStatement;
import java.sql.Date;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

/**
 * Đọc và ghi dữ liệu khách sạn trực tiếp qua JDBC. Tên trường record khớp tên cột (snake_case
 * đổi sang camelCase). Việc ghi quan trọng đi qua procedure trong database/02_procedures.sql.
 */
@Component
public class HotelStore {

	public record RoomTypeRow(Long typeId, String typeName, Long pricePerNight, Integer capacity) {
	}

	/** available: null khi không hỏi theo ngày, 1 còn trống, 0 không. */
	public record RoomRow(Long roomId, String roomNo, Integer floorNo, String status, Long typeId, String typeName,
			Long pricePerNight, Integer capacity, Integer available) {
	}

	public record ServiceRow(Long serviceId, String serviceName, Long price) {
	}

	public record CustomerRow(Long customerId, String fullName, String phone, String idNumber, String email) {
	}

	public record BookingRow(Long bookingId, LocalDate checkIn, LocalDate checkOut, String status, Long totalAmount,
			LocalDateTime createdAt, Long customerId, String fullName, String phone, String idNumber, String email,
			Long roomId, String roomNo, Integer floorNo, String roomStatus, Long typeId, String typeName,
			Long pricePerNight, Integer capacity) {
	}

	public record BookingServiceRow(Long serviceId, String serviceName, Long price, Integer quantity) {
	}

	private static final String BOOKING_SELECT = """
			SELECT b.booking_id, b.check_in, b.check_out, b.status, b.total_amount, b.created_at,
			       c.customer_id, c.full_name, c.phone, c.id_number, c.email,
			       r.room_id, r.room_no, r.floor_no, r.status AS room_status,
			       t.type_id, t.type_name, t.price_per_night, t.capacity
			FROM bookings b
			JOIN customers c ON c.customer_id = b.customer_id
			JOIN rooms r ON r.room_id = b.room_id
			JOIN room_types t ON t.type_id = r.type_id
			""";

	private final JdbcClient jdbc;
	private final JdbcTemplate template;

	public HotelStore(JdbcClient jdbc, JdbcTemplate template) {
		this.jdbc = jdbc;
		this.template = template;
	}

	public List<RoomTypeRow> roomTypes() {
		return jdbc.sql("SELECT type_id, type_name, price_per_night, capacity FROM room_types ORDER BY type_id")
				.query(RoomTypeRow.class).list();
	}

	/**
	 * Truyền cả hai ngày để có cột available, null cả hai để bỏ qua. Điều kiện chồng ngày giống BOOK_ROOM
	 * (database/02_procedures.sql); sửa một bên thì sửa cả hai.
	 */
	public List<RoomRow> rooms(LocalDate checkIn, LocalDate checkOut) {
		boolean byDate = checkIn != null && checkOut != null;
		String available = byDate ? """
				CASE WHEN r.status = 'ACTIVE' AND NOT EXISTS (
				       SELECT 1 FROM bookings b
				       WHERE b.room_id = r.room_id
				         AND b.status IN ('BOOKED', 'CHECKED_IN')
				         AND b.check_in < :checkOut
				         AND b.check_out > :checkIn) THEN 1 ELSE 0 END""" : "CAST(NULL AS NUMBER)";
		var spec = jdbc.sql("""
				SELECT r.room_id, r.room_no, r.floor_no, r.status,
				       t.type_id, t.type_name, t.price_per_night, t.capacity,
				       %s AS available
				FROM rooms r
				JOIN room_types t ON t.type_id = r.type_id
				ORDER BY r.room_no""".formatted(available));
		if (byDate) {
			spec = spec.param("checkIn", Date.valueOf(checkIn)).param("checkOut", Date.valueOf(checkOut));
		}
		return spec.query(RoomRow.class).list();
	}

	public List<ServiceRow> services() {
		return jdbc.sql("SELECT service_id, service_name, price FROM services ORDER BY service_id")
				.query(ServiceRow.class).list();
	}

	public List<CustomerRow> customers() {
		return jdbc.sql("SELECT customer_id, full_name, phone, id_number, email FROM customers ORDER BY customer_id")
				.query(CustomerRow.class).list();
	}

	public long createCustomer(String fullName, String phone, String idNumber, String email) {
		var keys = new GeneratedKeyHolder();
		jdbc.sql("INSERT INTO customers (full_name, phone, id_number, email) VALUES (:name, :phone, :idNumber, :email)")
				.param("name", fullName).param("phone", phone).param("idNumber", idNumber).param("email", email)
				.update(keys, "CUSTOMER_ID");
		return keys.getKey().longValue();
	}

	public List<BookingRow> bookings() {
		return jdbc.sql(BOOKING_SELECT + "ORDER BY b.booking_id DESC").query(BookingRow.class).list();
	}

	public BookingRow booking(long id) {
		return jdbc.sql(BOOKING_SELECT + "WHERE b.booking_id = :id").param("id", id).query(BookingRow.class)
				.optional().orElseThrow(() -> new NotFoundException("Booking " + id + " không tồn tại"));
	}

	public List<BookingServiceRow> bookingServices(long id) {
		return jdbc.sql("""
				SELECT s.service_id, s.service_name, s.price, x.quantity
				FROM booking_services x
				JOIN services s ON s.service_id = x.service_id
				WHERE x.booking_id = :id
				ORDER BY s.service_id""").param("id", id).query(BookingServiceRow.class).list();
	}

	/** Gọi BOOK_ROOM, trả ID booking mới. */
	public long bookRoom(long customerId, long roomId, LocalDate checkIn, LocalDate checkOut) {
		return template.execute((java.sql.Connection con) -> {
			try (CallableStatement cs = con.prepareCall("{call book_room(?, ?, ?, ?, ?)}")) {
				cs.setLong(1, customerId);
				cs.setLong(2, roomId);
				cs.setDate(3, Date.valueOf(checkIn));
				cs.setDate(4, Date.valueOf(checkOut));
				cs.registerOutParameter(5, Types.NUMERIC);
				cs.execute();
				return cs.getLong(5);
			}
		});
	}

	/** Gọi CHANGE_BOOKING_STATUS; procedure chỉ kiểm tra trạng thái nguồn. */
	public void changeStatus(long id, BookingAction action) {
		var step = switch (action) {
			case CHECK_IN -> new String[] { "BOOKED", "CHECKED_IN" };
			case CHECK_OUT -> new String[] { "CHECKED_IN", "CHECKED_OUT" };
			case CANCEL -> new String[] { "BOOKED", "CANCELLED" };
		};
		template.update("BEGIN change_booking_status(?, ?, ?); END;", id, step[0], step[1]);
	}

	/** Gọi ADD_BOOKING_SERVICE. */
	public void addService(long id, long serviceId, int quantity) {
		template.update("BEGIN add_booking_service(?, ?, ?); END;", id, serviceId, quantity);
	}

}

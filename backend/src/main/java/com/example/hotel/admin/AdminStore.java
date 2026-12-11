package com.example.hotel.admin;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

import com.example.hotel.service.NotFoundException;

/** Các thao tác của trang quản trị qua JDBC: CRUD danh mục, tài khoản và thống kê dashboard. */
@Component
public class AdminStore {

	public record RoomTypeInput(String typeName, Long pricePerNight, Integer capacity) {
	}

	public record RoomInput(String roomNo, Long typeId, Integer floorNo, String roomStatus) {
	}

	public record ServiceInput(String serviceName, Long price) {
	}

	public record CustomerInput(String fullName, String phone, String idNumber, String email) {
	}

	public record UserRow(Long userId, String username, String fullName, String role, String active,
			LocalDateTime createdAt) {
	}

	public record LoginRow(Long userId, String username, String fullName, String role, String active,
			String passwordHash) {
	}

	public record NewUser(String username, String fullName, String passwordHash, String role, String active) {
	}

	public record UserUpdate(String fullName, String role, String active) {
	}

	public record SummaryRow(Long roomsTotal, Long roomsMaintenance, Long roomsOccupiedToday, Long arrivalsToday,
			Long departuresToday, Long bookingsBooked, Long bookingsCheckedIn, Long customersTotal,
			Long revenueThisMonth) {
	}

	public record RevenueRow(String month, Long revenue, Long bookings) {
	}

	public record RoomTypeStatRow(Long typeId, String typeName, Long rooms, Long bookings, Long revenue) {
	}

	private final JdbcClient jdbc;

	public AdminStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** INSERT rồi lấy khoá tự tăng của cột idColumn. */
	private long insert(String sql, String idColumn, java.util.Map<String, Object> params) {
		var keys = new GeneratedKeyHolder();
		jdbc.sql(sql).params(params).update(keys, idColumn);
		return keys.getKey().longValue();
	}

	/** UPDATE hoặc DELETE phải chạm đúng một dòng, nếu không là 404. */
	private static void expectOne(int rows) {
		if (rows == 0) {
			throw new NotFoundException("Không tìm thấy bản ghi");
		}
	}

	// ---------- Danh mục ----------

	public long createRoomType(RoomTypeInput in) {
		return insert("INSERT INTO room_types (type_name, price_per_night, capacity) VALUES (:name, :price, :cap)",
				"TYPE_ID", java.util.Map.of("name", in.typeName(), "price", in.pricePerNight(), "cap", in.capacity()));
	}

	public void updateRoomType(long id, RoomTypeInput in) {
		expectOne(jdbc.sql("""
				UPDATE room_types SET type_name = :name, price_per_night = :price, capacity = :cap
				WHERE type_id = :id""").param("name", in.typeName()).param("price", in.pricePerNight())
				.param("cap", in.capacity()).param("id", id).update());
	}

	public void deleteRoomType(long id) {
		expectOne(jdbc.sql("DELETE FROM room_types WHERE type_id = :id").param("id", id).update());
	}

	public long createRoom(RoomInput in) {
		return insert("INSERT INTO rooms (room_no, type_id, floor_no, status) VALUES (:no, :type, :floor, :status)",
				"ROOM_ID", java.util.Map.of("no", in.roomNo(), "type", in.typeId(), "floor", in.floorNo(),
						"status", status(in.roomStatus())));
	}

	public void updateRoom(long id, RoomInput in) {
		expectOne(jdbc.sql("""
				UPDATE rooms SET room_no = :no, type_id = :type, floor_no = :floor, status = :status
				WHERE room_id = :id""").param("no", in.roomNo()).param("type", in.typeId())
				.param("floor", in.floorNo()).param("status", status(in.roomStatus())).param("id", id).update());
	}

	public void deleteRoom(long id) {
		expectOne(jdbc.sql("DELETE FROM rooms WHERE room_id = :id").param("id", id).update());
	}

	private static String status(String value) {
		return value == null || value.isBlank() ? "ACTIVE" : value;
	}

	public long createService(ServiceInput in) {
		return insert("INSERT INTO services (service_name, price) VALUES (:name, :price)", "SERVICE_ID",
				java.util.Map.of("name", in.serviceName(), "price", in.price()));
	}

	public void updateService(long id, ServiceInput in) {
		expectOne(jdbc.sql("UPDATE services SET service_name = :name, price = :price WHERE service_id = :id")
				.param("name", in.serviceName()).param("price", in.price()).param("id", id).update());
	}

	public void deleteService(long id) {
		expectOne(jdbc.sql("DELETE FROM services WHERE service_id = :id").param("id", id).update());
	}

	public void updateCustomer(long id, CustomerInput in) {
		expectOne(jdbc.sql("""
				UPDATE customers SET full_name = :name, phone = :phone, id_number = :idNumber, email = :email
				WHERE customer_id = :id""").param("name", in.fullName()).param("phone", in.phone())
				.param("idNumber", in.idNumber()).param("email", in.email()).param("id", id).update());
	}

	public void deleteCustomer(long id) {
		expectOne(jdbc.sql("DELETE FROM customers WHERE customer_id = :id").param("id", id).update());
	}

	// ---------- Tài khoản ----------

	/** Danh sách không trả password_hash; chỉ findLogin mới đọc mã băm. */
	public List<UserRow> users() {
		return jdbc.sql("SELECT user_id, username, full_name, role, active, created_at FROM app_users ORDER BY user_id")
				.query(UserRow.class).list();
	}

	/** Dùng khi đăng nhập; rỗng nếu không có tài khoản này. */
	public Optional<LoginRow> findLogin(String username) {
		return jdbc.sql("""
				SELECT user_id, username, full_name, role, active, password_hash
				FROM app_users WHERE username = LOWER(:username)""").param("username", username)
				.query(LoginRow.class).optional();
	}

	public long createUser(NewUser in) {
		return insert("""
				INSERT INTO app_users (username, full_name, password_hash, role, active)
				VALUES (LOWER(:username), :name, :hash, :role, :active)""", "USER_ID",
				java.util.Map.of("username", in.username(), "name", in.fullName(), "hash", in.passwordHash(),
						"role", in.role(), "active", in.active() == null ? "Y" : in.active()));
	}

	public void updateUser(long id, UserUpdate in) {
		expectOne(jdbc.sql("UPDATE app_users SET full_name = :name, role = :role, active = :active WHERE user_id = :id")
				.param("name", in.fullName()).param("role", in.role()).param("active", in.active()).param("id", id)
				.update());
	}

	public void changePassword(long id, String passwordHash) {
		expectOne(jdbc.sql("UPDATE app_users SET password_hash = :hash WHERE user_id = :id")
				.param("hash", passwordHash).param("id", id).update());
	}

	// ---------- Thống kê ----------

	public SummaryRow summary() {
		return jdbc.sql("""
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
				FROM dual""").query(SummaryRow.class).single();
	}

	/** Doanh thu 6 tháng gần nhất, tính theo ngày trả phòng của booking CHECKED_OUT. Tháng không có vẫn hiện 0. */
	public List<RevenueRow> revenue() {
		return jdbc.sql("""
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
				ORDER BY m.month_start""").query(RevenueRow.class).list();
	}

	public List<RoomTypeStatRow> roomTypeStats() {
		return jdbc.sql("""
				SELECT t.type_id, t.type_name,
				       COUNT(DISTINCT r.room_id) AS rooms,
				       COUNT(b.booking_id) AS bookings,
				       NVL(SUM(CASE WHEN b.status = 'CHECKED_OUT' THEN b.total_amount END), 0) AS revenue
				FROM room_types t
				LEFT JOIN rooms r ON r.type_id = t.type_id
				LEFT JOIN bookings b ON b.room_id = r.room_id AND b.status <> 'CANCELLED'
				GROUP BY t.type_id, t.type_name
				ORDER BY revenue DESC, t.type_id""").query(RoomTypeStatRow.class).list();
	}

}

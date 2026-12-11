package com.example.hotel.admin;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import com.example.hotel.ords.OrdsClient;
import com.example.hotel.ords.OrdsClient.Items;
import com.example.hotel.ords.OrdsException;

/**
 * Các thao tác của trang quản trị qua ORDS (khối thứ hai của database/05_ords_api.sql).
 * Tên trường record khớp tên cột hoặc tên bind của handler (snake_case).
 */
@Component
public class AdminStore {

	public record RoomTypeInput(String typeName, Long pricePerNight, Integer capacity) {
	}

	/** roomStatus: ORDS dành sẵn một số tên bind, nên không dùng tên "status". */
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

	private record PasswordUpdate(String passwordHash) {
	}

	private record Created(Long id) {
	}

	public record SummaryRow(Long roomsTotal, Long roomsMaintenance, Long roomsOccupiedToday, Long arrivalsToday,
			Long departuresToday, Long bookingsBooked, Long bookingsCheckedIn, Long customersTotal,
			Long revenueThisMonth) {
	}

	public record RevenueRow(String month, Long revenue, Long bookings) {
	}

	public record RoomTypeStatRow(Long typeId, String typeName, Long rooms, Long bookings, Long revenue) {
	}

	private final OrdsClient ords;

	public AdminStore(OrdsClient ords) {
		this.ords = ords;
	}

	// ---------- Danh mục ----------

	public long createRoomType(RoomTypeInput in) {
		return ords.post(in, Created.class, "/room-types").id();
	}

	public void updateRoomType(long id, RoomTypeInput in) {
		ords.put(in, "/room-types/{id}", id);
	}

	public void deleteRoomType(long id) {
		ords.delete("/room-types/{id}", id);
	}

	public long createRoom(RoomInput in) {
		return ords.post(in, Created.class, "/rooms").id();
	}

	public void updateRoom(long id, RoomInput in) {
		ords.put(in, "/rooms/{id}", id);
	}

	public void deleteRoom(long id) {
		ords.delete("/rooms/{id}", id);
	}

	public long createService(ServiceInput in) {
		return ords.post(in, Created.class, "/services").id();
	}

	public void updateService(long id, ServiceInput in) {
		ords.put(in, "/services/{id}", id);
	}

	public void deleteService(long id) {
		ords.delete("/services/{id}", id);
	}

	public void updateCustomer(long id, CustomerInput in) {
		ords.put(in, "/customers/{id}", id);
	}

	public void deleteCustomer(long id) {
		ords.delete("/customers/{id}", id);
	}

	// ---------- Tài khoản ----------

	public List<UserRow> users() {
		return ords.get(new ParameterizedTypeReference<Items<UserRow>>() {
		}, "/users").items();
	}

	/** Dùng khi đăng nhập; rỗng nếu không có tài khoản này. */
	public Optional<LoginRow> findLogin(String username) {
		try {
			return Optional.of(ords.get(new ParameterizedTypeReference<LoginRow>() {
			}, "/users/login/{username}", username));
		} catch (OrdsException e) {
			if (e.httpStatus() == 404) {
				return Optional.empty();
			}
			throw e;
		}
	}

	public long createUser(NewUser in) {
		return ords.post(in, Created.class, "/users").id();
	}

	public void updateUser(long id, UserUpdate in) {
		ords.put(in, "/users/{id}", id);
	}

	public void changePassword(long id, String passwordHash) {
		ords.put(new PasswordUpdate(passwordHash), "/users/{id}/password", id);
	}

	// ---------- Thống kê ----------

	public SummaryRow summary() {
		return ords.get(new ParameterizedTypeReference<SummaryRow>() {
		}, "/stats/summary");
	}

	public List<RevenueRow> revenue() {
		return ords.get(new ParameterizedTypeReference<Items<RevenueRow>>() {
		}, "/stats/revenue").items();
	}

	public List<RoomTypeStatRow> roomTypeStats() {
		return ords.get(new ParameterizedTypeReference<Items<RoomTypeStatRow>>() {
		}, "/stats/room-types").items();
	}

}

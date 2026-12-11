package com.example.hotel.admin;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.example.hotel.admin.AdminStore.RevenueRow;
import com.example.hotel.admin.AdminStore.RoomTypeStatRow;
import com.example.hotel.admin.AdminStore.SummaryRow;
import com.example.hotel.admin.AdminStore.UserRow;
import com.example.hotel.security.Role;

/** DTO của /api/admin/**. Giới hạn độ dài khớp cột trong database/01_schema.sql và 04_admin.sql. */
public final class AdminDtos {

	private AdminDtos() {
	}

	public record RoomTypeRequest(
			@NotBlank @Size(max = 50) String name,
			@NotNull @Min(1) @Max(999_999_999_999L) Long pricePerNight,
			@NotNull @Min(1) @Max(99) Integer capacity) {
	}

	public record RoomRequest(
			@NotBlank @Size(max = 10) String roomNo,
			@NotNull Long typeId,
			@NotNull @Min(0) @Max(99) Integer floorNo,
			@NotNull @Pattern(regexp = "ACTIVE|MAINTENANCE") String status) {
	}

	public record ServiceRequest(
			@NotBlank @Size(max = 100) String name,
			@NotNull @Min(0) @Max(999_999_999_999L) Long price) {
	}

	public record CustomerRequest(
			@NotBlank @Size(max = 100) String fullName,
			@NotBlank @Pattern(regexp = "\\d{9,15}", message = "chỉ gồm 9 đến 15 chữ số") String phone,
			@NotBlank @Size(max = 20) String idNumber,
			@Email @Size(max = 100) String email) {
	}

	public record UserDto(Long id, String username, String fullName, Role role, boolean active,
			LocalDateTime createdAt) {
		static UserDto of(UserRow u) {
			return new UserDto(u.userId(), u.username(), u.fullName(), Role.valueOf(u.role()), "Y".equals(u.active()),
					u.createdAt());
		}
	}

	public record CreateUserRequest(
			@NotBlank @Pattern(regexp = "[a-zA-Z0-9._-]{3,50}", message = "3 đến 50 ký tự: chữ, số, . _ -") String username,
			@NotBlank @Size(max = 100) String fullName,
			@NotBlank @Size(min = 8, max = 72, message = "dài 8 đến 72 ký tự") String password,
			@NotNull Role role) {
	}

	public record UpdateUserRequest(@NotBlank @Size(max = 100) String fullName, @NotNull Role role,
			@NotNull Boolean active) {
	}

	public record ResetPasswordRequest(@NotBlank @Size(min = 8, max = 72, message = "dài 8 đến 72 ký tự") String password) {
	}

	public record DashboardDto(Summary summary, List<MonthRevenue> revenue, List<RoomTypeStat> roomTypes) {
	}

	public record Summary(long roomsTotal, long roomsMaintenance, long roomsOccupiedToday, long arrivalsToday,
			long departuresToday, long bookingsBooked, long bookingsCheckedIn, long customersTotal,
			long revenueThisMonth) {
		static Summary of(SummaryRow s) {
			return new Summary(n(s.roomsTotal()), n(s.roomsMaintenance()), n(s.roomsOccupiedToday()),
					n(s.arrivalsToday()), n(s.departuresToday()), n(s.bookingsBooked()), n(s.bookingsCheckedIn()),
					n(s.customersTotal()), n(s.revenueThisMonth()));
		}
	}

	/** month dạng YYYY-MM. */
	public record MonthRevenue(String month, long revenue, long bookings) {
		static MonthRevenue of(RevenueRow r) {
			return new MonthRevenue(r.month(), n(r.revenue()), n(r.bookings()));
		}
	}

	public record RoomTypeStat(long id, String name, long rooms, long bookings, long revenue) {
		static RoomTypeStat of(RoomTypeStatRow r) {
			return new RoomTypeStat(n(r.typeId()), r.typeName(), n(r.rooms()), n(r.bookings()), n(r.revenue()));
		}
	}

	private static long n(Long v) {
		return v == null ? 0 : v;
	}

}

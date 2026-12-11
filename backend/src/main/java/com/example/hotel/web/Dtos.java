package com.example.hotel.web;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.example.hotel.service.HotelStore.BookingRow;
import com.example.hotel.service.HotelStore.BookingServiceRow;
import com.example.hotel.service.HotelStore.CustomerRow;
import com.example.hotel.service.HotelStore.RoomRow;
import com.example.hotel.service.HotelStore.RoomTypeRow;
import com.example.hotel.service.HotelStore.ServiceRow;

/** Các DTO của REST API, gom một chỗ cho gọn. Hình dạng JSON giữ ổn định để frontend không phải đổi theo nguồn dữ liệu. */
public final class Dtos {

	private Dtos() {
	}

	public record RoomTypeDto(Long id, String name, Long pricePerNight, Integer capacity) {
		public static RoomTypeDto of(RoomTypeRow t) {
			return new RoomTypeDto(t.typeId(), t.typeName(), t.pricePerNight(), t.capacity());
		}
	}

	/** available = null khi không hỏi theo khoảng ngày. */
	public record RoomDto(Long id, String roomNo, Integer floorNo, String status, RoomTypeDto type, Boolean available) {
		public static RoomDto of(RoomRow r) {
			return new RoomDto(r.roomId(), r.roomNo(), r.floorNo(), r.status(),
					new RoomTypeDto(r.typeId(), r.typeName(), r.pricePerNight(), r.capacity()),
					r.available() == null ? null : r.available() == 1);
		}
	}

	public record CustomerDto(Long id, String fullName, String phone, String idNumber, String email) {
		public static CustomerDto of(CustomerRow c) {
			return new CustomerDto(c.customerId(), c.fullName(), c.phone(), c.idNumber(), c.email());
		}
	}

	public record CreateCustomerRequest(
			@NotBlank @Size(max = 100) String fullName,
			@NotBlank @Pattern(regexp = "\\d{9,15}", message = "chỉ gồm 9 đến 15 chữ số") String phone,
			@NotBlank @Size(max = 20) String idNumber,
			@Email @Size(max = 100) String email) {
	}

	public record ServiceDto(Long id, String name, Long price) {
		public static ServiceDto of(ServiceRow s) {
			return new ServiceDto(s.serviceId(), s.serviceName(), s.price());
		}
	}

	public record BookingServiceDto(Long serviceId, String name, Long price, Integer quantity) {
		public static BookingServiceDto of(BookingServiceRow i) {
			return new BookingServiceDto(i.serviceId(), i.serviceName(), i.price(), i.quantity());
		}
	}

	/** services = null trong danh sách, chỉ có ở màn chi tiết. */
	public record BookingDto(Long id, CustomerDto customer, RoomDto room, LocalDate checkIn, LocalDate checkOut,
			long nights, String status, Long totalAmount, LocalDateTime createdAt, List<BookingServiceDto> services) {
		public static BookingDto of(BookingRow b, List<BookingServiceDto> services) {
			var customer = new CustomerDto(b.customerId(), b.fullName(), b.phone(), b.idNumber(), b.email());
			var room = new RoomDto(b.roomId(), b.roomNo(), b.floorNo(), b.roomStatus(),
					new RoomTypeDto(b.typeId(), b.typeName(), b.pricePerNight(), b.capacity()), null);
			return new BookingDto(b.bookingId(), customer, room, b.checkIn(), b.checkOut(),
					ChronoUnit.DAYS.between(b.checkIn(), b.checkOut()), b.status(), b.totalAmount(), b.createdAt(),
					services);
		}
	}

	public record CreateBookingRequest(@NotNull Long customerId, @NotNull Long roomId, @NotNull LocalDate checkIn,
			@NotNull LocalDate checkOut) {
	}

	public record AddServiceRequest(@NotNull Long serviceId, @NotNull @Min(1) @Max(9999) Integer quantity) {
	}

}

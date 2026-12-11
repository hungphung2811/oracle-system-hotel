package com.example.hotel.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import com.example.hotel.ords.OrdsClient;
import com.example.hotel.ords.OrdsClient.Items;
import com.example.hotel.ords.OrdsException;

/** Đọc và ghi dữ liệu qua module ORDS "hotel". Tên trường khớp tên cột trong database/04_ords_api.sql. */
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

	private record NewCustomer(String fullName, String phone, String idNumber, String email) {
	}

	private record NewBooking(long customerId, long roomId, LocalDate checkIn, LocalDate checkOut) {
	}

	private record Created(Long customerId, Long bookingId) {
	}

	private final OrdsClient ords;

	public HotelStore(OrdsClient ords) {
		this.ords = ords;
	}

	public List<RoomTypeRow> roomTypes() {
		return ords.get(new ParameterizedTypeReference<Items<RoomTypeRow>>() {
		}, "/room-types").items();
	}

	/** Truyền cả hai ngày để có cột available, null cả hai để bỏ qua. */
	public List<RoomRow> rooms(LocalDate checkIn, LocalDate checkOut) {
		var type = new ParameterizedTypeReference<Items<RoomRow>>() {
		};
		return checkIn == null || checkOut == null
				? ords.get(type, "/rooms").items()
				: ords.get(type, "/rooms?check_in={in}&check_out={out}", checkIn, checkOut).items();
	}

	public List<ServiceRow> services() {
		return ords.get(new ParameterizedTypeReference<Items<ServiceRow>>() {
		}, "/services").items();
	}

	public List<CustomerRow> customers() {
		return ords.get(new ParameterizedTypeReference<Items<CustomerRow>>() {
		}, "/customers").items();
	}

	public long createCustomer(String fullName, String phone, String idNumber, String email) {
		return ords.post(new NewCustomer(fullName, phone, idNumber, email), Created.class, "/customers")
				.customerId();
	}

	public List<BookingRow> bookings() {
		return ords.get(new ParameterizedTypeReference<Items<BookingRow>>() {
		}, "/bookings").items();
	}

	public BookingRow booking(long id) {
		try {
			return ords.get(new ParameterizedTypeReference<BookingRow>() {
			}, "/bookings/{id}", id);
		} catch (OrdsException e) {
			if (e.httpStatus() == 404) {
				throw new NotFoundException("Booking " + id + " không tồn tại");
			}
			throw e;
		}
	}

	public List<BookingServiceRow> bookingServices(long id) {
		return ords.get(new ParameterizedTypeReference<Items<BookingServiceRow>>() {
		}, "/bookings/{id}/services", id).items();
	}

	/** Gọi BOOK_ROOM, trả ID booking mới. */
	public long bookRoom(long customerId, long roomId, LocalDate checkIn, LocalDate checkOut) {
		return ords.post(new NewBooking(customerId, roomId, checkIn, checkOut), Created.class, "/bookings")
				.bookingId();
	}

	/** Gọi CHANGE_BOOKING_STATUS; bước chuyển ứng với action do handler ORDS quyết định. */
	public void changeStatus(long id, BookingAction action) {
		ords.post(Map.of("action", action.name()), "/bookings/{id}/status", id);
	}

	/** Gọi ADD_BOOKING_SERVICE. */
	public void addService(long id, long serviceId, int quantity) {
		ords.post(Map.of("service_id", serviceId, "quantity", quantity), "/bookings/{id}/services", id);
	}

}

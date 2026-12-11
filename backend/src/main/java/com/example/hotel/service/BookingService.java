package com.example.hotel.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.hotel.web.Dtos.BookingDto;
import com.example.hotel.web.Dtos.BookingServiceDto;
import com.example.hotel.web.Dtos.RoomDto;

import lombok.RequiredArgsConstructor;

/** Mỗi thao tác ghi là một lời gọi ORDS; ORDS tự commit khi handler chạy xong không lỗi. */
@Service
@RequiredArgsConstructor
public class BookingService {

	private final HotelStore store;

	public List<RoomDto> rooms(LocalDate checkIn, LocalDate checkOut) {
		boolean byDate = checkIn != null && checkOut != null && checkOut.isAfter(checkIn);
		return store.rooms(byDate ? checkIn : null, byDate ? checkOut : null).stream().map(RoomDto::of).toList();
	}

	public List<BookingDto> list() {
		return store.bookings().stream().map(b -> BookingDto.of(b, null)).toList();
	}

	public BookingDto detail(long id) {
		var booking = store.booking(id);
		var services = store.bookingServices(id).stream().map(BookingServiceDto::of).toList();
		return BookingDto.of(booking, services);
	}

	public BookingDto book(long customerId, long roomId, LocalDate checkIn, LocalDate checkOut) {
		return detail(store.bookRoom(customerId, roomId, checkIn, checkOut));
	}

	public BookingDto changeStatus(long id, BookingAction action) {
		store.changeStatus(id, action);
		return detail(id);
	}

	public BookingDto addService(long id, long serviceId, int quantity) {
		store.addService(id, serviceId, quantity);
		return detail(id);
	}

}

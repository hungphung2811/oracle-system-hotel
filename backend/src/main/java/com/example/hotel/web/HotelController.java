package com.example.hotel.web;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.hotel.service.BookingAction;
import com.example.hotel.service.BookingService;
import com.example.hotel.service.HotelStore;
import com.example.hotel.web.Dtos.AddServiceRequest;
import com.example.hotel.web.Dtos.BookingDto;
import com.example.hotel.web.Dtos.CreateBookingRequest;
import com.example.hotel.web.Dtos.CreateCustomerRequest;
import com.example.hotel.web.Dtos.CustomerDto;
import com.example.hotel.web.Dtos.RoomDto;
import com.example.hotel.web.Dtos.RoomTypeDto;
import com.example.hotel.web.Dtos.ServiceDto;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class HotelController {

	private final BookingService bookingService;
	private final HotelStore store;

	@GetMapping("/room-types")
	public List<RoomTypeDto> roomTypes() {
		return store.roomTypes().stream().map(RoomTypeDto::of).toList();
	}

	/** Truyền checkIn và checkOut để biết phòng nào còn trống trong khoảng ngày đó. */
	@GetMapping("/rooms")
	public List<RoomDto> rooms(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut) {
		return bookingService.rooms(checkIn, checkOut);
	}

	@GetMapping("/services")
	public List<ServiceDto> services() {
		return store.services().stream().map(ServiceDto::of).toList();
	}

	@GetMapping("/customers")
	public List<CustomerDto> customers() {
		return store.customers().stream().map(CustomerDto::of).toList();
	}

	@PostMapping("/customers")
	@ResponseStatus(HttpStatus.CREATED)
	public CustomerDto createCustomer(@Valid @RequestBody CreateCustomerRequest req) {
		String fullName = req.fullName().strip();
		String idNumber = req.idNumber().strip();
		String email = req.email() == null || req.email().isBlank() ? null : req.email().strip();
		long id = store.createCustomer(fullName, req.phone(), idNumber, email);
		return new CustomerDto(id, fullName, req.phone(), idNumber, email);
	}

	@GetMapping("/bookings")
	public List<BookingDto> bookings() {
		return bookingService.list();
	}

	@GetMapping("/bookings/{id}")
	public BookingDto booking(@PathVariable long id) {
		return bookingService.detail(id);
	}

	@PostMapping("/bookings")
	@ResponseStatus(HttpStatus.CREATED)
	public BookingDto book(@Valid @RequestBody CreateBookingRequest req) {
		return bookingService.book(req.customerId(), req.roomId(), req.checkIn(), req.checkOut());
	}

	@PostMapping("/bookings/{id}/check-in")
	public BookingDto checkIn(@PathVariable long id) {
		return bookingService.changeStatus(id, BookingAction.CHECK_IN);
	}

	@PostMapping("/bookings/{id}/check-out")
	public BookingDto checkOut(@PathVariable long id) {
		return bookingService.changeStatus(id, BookingAction.CHECK_OUT);
	}

	@PostMapping("/bookings/{id}/cancel")
	public BookingDto cancel(@PathVariable long id) {
		return bookingService.changeStatus(id, BookingAction.CANCEL);
	}

	@PostMapping("/bookings/{id}/services")
	public BookingDto addService(@PathVariable long id, @Valid @RequestBody AddServiceRequest req) {
		return bookingService.addService(id, req.serviceId(), req.quantity());
	}

}

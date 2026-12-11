package com.example.hotel.service;

/** Thao tác đổi trạng thái booking. HotelStore.changeStatus ánh xạ sang bước chuyển của CHANGE_BOOKING_STATUS. */
public enum BookingAction {

	/** BOOKED sang CHECKED_IN. */
	CHECK_IN,
	/** CHECKED_IN sang CHECKED_OUT. */
	CHECK_OUT,
	/** BOOKED sang CANCELLED. */
	CANCEL

}

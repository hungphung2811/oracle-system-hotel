package com.example.hotel.security;

/** Vai trò lưu ở cột APP_USERS.ROLE. */
public enum Role {

	/** Toàn quyền, gồm trang quản trị /api/admin/**. */
	ADMIN,
	/** Màn hình lễ tân: xem phòng, đặt phòng, thêm khách. */
	RECEPTIONIST

}

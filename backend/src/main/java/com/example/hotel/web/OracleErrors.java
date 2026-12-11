package com.example.hotel.web;

import org.springframework.http.HttpStatus;

/** Ánh xạ lỗi RAISE_APPLICATION_ERROR (-20000..-20999) của procedure sang HTTP. */
final class OracleErrors {

	private OracleErrors() {
	}

	static boolean isApplicationError(int errorCode) {
		return errorCode >= 20000 && errorCode <= 20999;
	}

	/** Trùng khoá (ORA-00001), CHECK (02290), khoá ngoại (02291, 02292), NOT NULL (01400). */
	static boolean isConstraintViolation(int errorCode) {
		return switch (errorCode) {
			case 1, 1400, 2290, 2291, 2292 -> true;
			default -> false;
		};
	}

	static HttpStatus status(int errorCode) {
		return switch (errorCode) {
			case 20003, 20005, 20012 -> HttpStatus.NOT_FOUND;
			case 20013 -> HttpStatus.BAD_REQUEST;
			case 20002, 20004, 20010, 20011 -> HttpStatus.CONFLICT;
			default -> HttpStatus.BAD_REQUEST;
		};
	}

	/** Lấy câu thông báo ở dòng đầu, bỏ tiền tố "ORA-20002: " và các dòng ORA-06512 phía sau. */
	static String message(String raw) {
		if (raw == null) {
			return "";
		}
		String first = raw.lines().findFirst().orElse("").strip();
		return first.replaceFirst("^ORA-\\d{5}:\\s*", "");
	}

}

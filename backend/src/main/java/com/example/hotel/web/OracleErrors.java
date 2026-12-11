package com.example.hotel.web;

import java.sql.SQLException;

import org.springframework.http.HttpStatus;

/** Ánh xạ lỗi RAISE_APPLICATION_ERROR (-20000..-20999) của procedure sang HTTP. */
final class OracleErrors {

	private OracleErrors() {
	}

	/** Tìm SQLException gốc trong chuỗi nguyên nhân của lỗi Spring JDBC; null nếu không có. */
	static SQLException sqlException(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
			if (t instanceof SQLException sql) {
				return sql;
			}
		}
		return null;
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

	/** Câu thông báo cho lỗi ràng buộc, theo mã ORA. */
	static String constraintMessage(int errorCode) {
		return switch (errorCode) {
			case 1 -> "Giá trị đã tồn tại (trùng tên, số phòng, số điện thoại, CCCD hoặc tên đăng nhập)";
			case 2291 -> "Dữ liệu tham chiếu không tồn tại";
			case 2292 -> "Không xoá được vì bản ghi đang được dùng (ví dụ phòng đã có booking)";
			case 1400 -> "Thiếu dữ liệu bắt buộc";
			default -> "Dữ liệu không hợp lệ theo ràng buộc của bảng";
		};
	}

	static HttpStatus status(int errorCode) {
		return switch (errorCode) {
			case 20003, 20005, 20012, 20020 -> HttpStatus.NOT_FOUND;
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

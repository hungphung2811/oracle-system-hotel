package com.example.hotel.ords;

/**
 * ORDS trả lỗi. oraCode là SQLCODE (âm, ví dụ -20002) khi handler PL/SQL bắt được lỗi, null nếu không có.
 */
public class OrdsException extends RuntimeException {

	private final int httpStatus;
	private final Integer oraCode;

	public OrdsException(int httpStatus, Integer oraCode, String message) {
		super(message);
		this.httpStatus = httpStatus;
		this.oraCode = oraCode;
	}

	public int httpStatus() {
		return httpStatus;
	}

	/** Mã lỗi Oracle dạng dương (20002), null nếu không có. */
	public Integer oraCode() {
		return oraCode == null ? null : Math.abs(oraCode);
	}

}

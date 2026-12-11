package com.example.hotel.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class OracleErrorsTest {

	@Test
	void layCauThongBaoDauTien() {
		String raw = """
				ORA-20002: Phòng đã có người đặt trong khoảng ngày này
				ORA-06512: at "HOTEL_ADMIN.BOOK_ROOM", line 50
				""";
		assertThat(OracleErrors.message(raw)).isEqualTo("Phòng đã có người đặt trong khoảng ngày này");
	}

	@Test
	void anhXaMaLoiSangHttp() {
		assertThat(OracleErrors.status(20002)).isEqualTo(HttpStatus.CONFLICT);
		assertThat(OracleErrors.status(20005)).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(OracleErrors.status(20001)).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(OracleErrors.isApplicationError(1)).isFalse();
	}

	@Test
	void nhanRaLoiRangBuoc() {
		assertThat(OracleErrors.isConstraintViolation(1)).isTrue();
		assertThat(OracleErrors.isConstraintViolation(2291)).isTrue();
		assertThat(OracleErrors.isConstraintViolation(20002)).isFalse();
	}

}

package com.example.hotel.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.UncategorizedSQLException;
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

	@Test
	void layMaLoiOracleTuLoiSpringJdbc() {
		var sql = new SQLException("ORA-20002: Phòng đã có người đặt trong khoảng ngày này\nORA-06512: at line 1", "72000", 20002);
		var spring = new UncategorizedSQLException("call", "BEGIN book_room(...)", sql);

		assertThat((Object) OracleErrors.sqlException(spring)).isSameAs(sql);
		assertThat((Object) OracleErrors.sqlException(new RuntimeException("không phải lỗi SQL"))).isNull();

		var pd = new ApiExceptionHandler().database(spring);
		assertThat(pd.getStatus()).isEqualTo(409);
		assertThat(pd.getDetail()).isEqualTo("Phòng đã có người đặt trong khoảng ngày này");
		assertThat(pd.getProperties()).containsEntry("oraCode", "ORA-20002");
	}

	@Test
	void loiRangBuocTraVeConflictKemMaOra() {
		var sql = new SQLException("ORA-02292: integrity constraint violated", "23000", 2292);
		var pd = new ApiExceptionHandler().database(new org.springframework.dao.DataIntegrityViolationException("x", sql));

		assertThat(pd.getStatus()).isEqualTo(409);
		assertThat(pd.getProperties()).containsEntry("oraCode", "ORA-02292");
	}

	@Test
	void loiHaTangTraVeBadGatewayKhongLoChiTiet() {
		var pd = new ApiExceptionHandler().database(new org.springframework.dao.DataAccessResourceFailureException("hết kết nối"));

		assertThat(pd.getStatus()).isEqualTo(502);
		assertThat(pd.getDetail()).doesNotContain("hết kết nối");
	}

}

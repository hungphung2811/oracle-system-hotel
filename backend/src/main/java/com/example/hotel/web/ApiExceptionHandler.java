package com.example.hotel.web;

import java.sql.SQLException;
import java.util.stream.Collectors;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import com.example.hotel.service.NotFoundException;

import lombok.extern.slf4j.Slf4j;

/** Trả lỗi dạng ProblemDetail, kèm mã ORA-200xx khi lỗi đến từ procedure. */
@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(NotFoundException.class)
	ProblemDetail notFound(NotFoundException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
	}

	@ExceptionHandler(ResponseStatusException.class)
	ProblemDetail status(ResponseStatusException e) {
		return ProblemDetail.forStatusAndDetail(e.getStatusCode(), e.getReason());
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ProblemDetail unreadable(HttpMessageNotReadableException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Dữ liệu gửi lên không đúng định dạng JSON");
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ProblemDetail invalid(MethodArgumentNotValidException e) {
		String detail = e.getBindingResult().getFieldErrors().stream()
				.map(f -> f.getField() + ": " + f.getDefaultMessage())
				.collect(Collectors.joining("; "));
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
	}

	/** Lỗi từ Oracle: RAISE_APPLICATION_ERROR của procedure, vi phạm ràng buộc, hoặc lỗi hạ tầng. */
	@ExceptionHandler(DataAccessException.class)
	ProblemDetail database(DataAccessException e) {
		SQLException sql = OracleErrors.sqlException(e);
		int code = sql == null ? 0 : sql.getErrorCode();
		if (OracleErrors.isApplicationError(code)) {
			ProblemDetail pd = ProblemDetail.forStatusAndDetail(OracleErrors.status(code),
					OracleErrors.message(sql.getMessage()));
			pd.setProperty("oraCode", "ORA-" + code);
			return pd;
		}
		if (OracleErrors.isConstraintViolation(code)) {
			ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
					OracleErrors.constraintMessage(code));
			pd.setProperty("oraCode", "ORA-" + String.format("%05d", code));
			return pd;
		}
		log.error("Lỗi cơ sở dữ liệu (ORA-{})", code, e);
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Lỗi khi truy cập cơ sở dữ liệu");
	}

	/** Đăng nhập sai hoặc tài khoản bị khoá. Lỗi đọc DB lúc đăng nhập bị Spring bọc trong InternalAuthenticationServiceException. */
	@ExceptionHandler(AuthenticationException.class)
	ProblemDetail authentication(AuthenticationException e) {
		if (e instanceof InternalAuthenticationServiceException) {
			log.error("Lỗi khi đọc tài khoản", e);
			return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Không kiểm tra được tài khoản");
		}
		String detail = e instanceof DisabledException ? "Tài khoản đã bị khoá"
				: "Sai tên đăng nhập hoặc mật khẩu";
		return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, detail);
	}

}

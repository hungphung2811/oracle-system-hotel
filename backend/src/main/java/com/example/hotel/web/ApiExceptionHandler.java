package com.example.hotel.web;

import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import com.example.hotel.ords.OrdsException;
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

	@ExceptionHandler(OrdsException.class)
	ProblemDetail ords(OrdsException e) {
		Integer code = e.oraCode();
		if (code != null && OracleErrors.isApplicationError(code)) {
			ProblemDetail pd = ProblemDetail.forStatusAndDetail(OracleErrors.status(code),
					OracleErrors.message(e.getMessage()));
			pd.setProperty("oraCode", "ORA-" + code);
			return pd;
		}
		if (code != null && OracleErrors.isConstraintViolation(code)) {
			ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
					OracleErrors.constraintMessage(code));
			pd.setProperty("oraCode", "ORA-" + String.format("%05d", code));
			return pd;
		}
		log.error("Lỗi từ ORDS (HTTP {}, ORA-{}): {}", e.httpStatus(), code, e.getMessage());
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Lỗi khi gọi cơ sở dữ liệu qua ORDS");
	}

	/** Đăng nhập sai hoặc tài khoản bị khoá. Lỗi gọi ORDS lúc đăng nhập bị Spring bọc trong InternalAuthenticationServiceException. */
	@ExceptionHandler(AuthenticationException.class)
	ProblemDetail authentication(AuthenticationException e) {
		if (e instanceof InternalAuthenticationServiceException) {
			log.error("Lỗi khi đọc tài khoản qua ORDS", e);
			return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Không kiểm tra được tài khoản qua ORDS");
		}
		String detail = e instanceof DisabledException ? "Tài khoản đã bị khoá"
				: "Sai tên đăng nhập hoặc mật khẩu";
		return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, detail);
	}

	@ExceptionHandler(ResourceAccessException.class)
	ProblemDetail unreachable(ResourceAccessException e) {
		log.error("Không kết nối được ORDS", e);
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Không kết nối được ORDS");
	}

}

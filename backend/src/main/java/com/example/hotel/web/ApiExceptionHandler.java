package com.example.hotel.web;

import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;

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
			return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
					"Dữ liệu vi phạm ràng buộc (trùng số điện thoại, CCCD hoặc tham chiếu không tồn tại)");
		}
		log.error("Lỗi từ ORDS (HTTP {}, ORA-{}): {}", e.httpStatus(), code, e.getMessage());
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Lỗi khi gọi cơ sở dữ liệu qua ORDS");
	}

	@ExceptionHandler(ResourceAccessException.class)
	ProblemDetail unreachable(ResourceAccessException e) {
		log.error("Không kết nối được ORDS", e);
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Không kết nối được ORDS");
	}

}

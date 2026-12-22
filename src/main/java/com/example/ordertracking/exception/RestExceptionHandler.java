package com.example.ordertracking.exception;

import com.example.ordertracking.dto.BaseResponse;
import com.example.ordertracking.dto.auth.FieldViolation;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.dao.OptimisticLockingFailureException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;

@Slf4j
@RestControllerAdvice
public class RestExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<BaseResponse<Void>> handleApplicationException(ApplicationException exception) {
        return ResponseEntity.status(exception.getHttpStatus()).body(BaseResponse.ofError(exception.getCode(), exception.getMessage()));
    }

    /** Optimistic locking: UPDATE ... WHERE version = ? không khớp dòng nào vì người khác vừa lưu trước. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<BaseResponse<Void>> handleOptimisticLock(OptimisticLockingFailureException exception) {
        ApplicationException conflict = ApplicationErrors.DATA_VERSION_CONFLICT;
        return ResponseEntity.status(conflict.getHttpStatus())
                .body(BaseResponse.ofError(conflict.getCode(), conflict.getMessage()));
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<BaseResponse<Void>> handleNotFound(EntityNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(BaseResponse.ofError(404, exception.getMessage()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<BaseResponse<Void>> handleAuthentication(AuthenticationException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"OrderTracking\"")
                .body(BaseResponse.ofError(401, "Vui lòng đăng nhập"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<BaseResponse<Void>> handleAccessDenied(AccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(BaseResponse.ofError(403, "Bạn không có quyền thực hiện yêu cầu này"));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        List<FieldViolation> errors = exception.getBindingResult().getAllErrors().stream()
                .map(error -> new FieldViolation(
                        error instanceof FieldError fieldError
                                ? fieldError.getField() : error.getObjectName(),
                        error.getDefaultMessage()))
                .toList();

        return ResponseEntity.status(status).headers(headers)
                .body(BaseResponse.ofError(400, "Dữ liệu gửi lên không hợp lệ", errors));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        String message = "Yêu cầu không hợp lệ";
        if (status.is5xxServerError()) {
            log.error("Lỗi khi xử lý request", exception);
            message = "Đã xảy ra lỗi, vui lòng thử lại sau";
        } else if (exception instanceof ResponseStatusException statusException
                && statusException.getReason() != null) {
            message = statusException.getReason();
        } else if (status.value() == 400) {
            message = "Dữ liệu gửi lên không hợp lệ";
        } else if (status.value() == 404) {
            message = "Không tìm thấy tài nguyên";
        }

        return super.handleExceptionInternal(exception, BaseResponse.ofError(status.value(), message), headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<BaseResponse<Void>> handleUnexpectedException(Exception exception) {
        log.error("Lỗi hệ thống ngoài dự kiến", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(BaseResponse.ofError(500, "Đã xảy ra lỗi, vui lòng thử lại sau"));
    }
}

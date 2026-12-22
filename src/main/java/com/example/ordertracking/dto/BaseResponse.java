package com.example.ordertracking.dto;

import com.example.ordertracking.dto.auth.FieldViolation;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
@JsonPropertyOrder({"meta", "data"})
public class BaseResponse<T> {

    private final Metadata meta;
    private final T data;

    public static <T> BaseResponse<T> ofSuccess(T data) {
        return new BaseResponse<>(new Metadata(200, "Thành công", null), data);
    }

    public static <T> BaseResponse<T> ofCreated(T data) {
        return new BaseResponse<>(new Metadata(201, "Tạo thành công", null), data);
    }

    public static BaseResponse<Void> ofError(int code, String message) {
        return ofError(code, message, null);
    }

    public static BaseResponse<Void> ofError(
            int code, String message, List<FieldViolation> errors) {
        return new BaseResponse<>(new Metadata(code, message, errors), null);
    }

    @Getter
    @AllArgsConstructor
    public static class Metadata {

        private final int code;
        private final String message;

        @JsonInclude(JsonInclude.Include.NON_NULL)
        private final List<FieldViolation> errors;
    }
}

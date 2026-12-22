package com.example.ordertracking.exception;

import lombok.Getter;

@Getter
public class ApplicationException extends RuntimeException {

    private final int code;
    private final int httpStatus;

    public ApplicationException(int code, int httpStatus, String message) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
    }
}

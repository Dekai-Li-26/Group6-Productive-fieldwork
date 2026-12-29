package com.lidekai.smartpool.exception;

/**
 * 业务异常。第一个参数同时作为 HTTP 状态码和响应体 code。
 */
public class BusinessException extends RuntimeException {

    private final Integer code;

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public Integer getCode() {
        return code;
    }
}

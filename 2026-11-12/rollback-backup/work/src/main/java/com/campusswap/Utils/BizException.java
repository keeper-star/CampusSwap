package com.campusswap.Utils;

/**
 * 业务异常：由全局异常处理器转成 { code, message } 响应。
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static BizException badRequest(String message) {
        return new BizException(40001, message);
    }

    public static BizException unauthorized(String message) {
        return new BizException(40101, message);
    }

    public static BizException forbidden(String message) {
        return new BizException(40301, message);
    }

    public static BizException notFound(String message) {
        return new BizException(40401, message);
    }

    public static BizException conflict(String message) {
        return new BizException(40901, message);
    }
}

package com.campusswap.Utils;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一响应结构：{ code, message, data }。
 * code = 0 表示成功；其余见 openapi.json 的“常见错误码”。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result {

    private int code;
    private String message;
    private Object data;

    public static Result ok() {
        return new Result(0, "OK", null);
    }

    public static Result ok(Object data) {
        return new Result(0, "OK", data);
    }

    public static Result fail(int code, String message) {
        return new Result(code, message, null);
    }
}

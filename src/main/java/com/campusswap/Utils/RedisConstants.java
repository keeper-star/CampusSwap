package com.campusswap.Utils;

import lombok.Data;

@Data
public class RedisConstants {
    public static final String TOKEN_KEY="login:token:";
    public static final  Long TOKEN_TIME=3600L;
    public static final String USER_KEY="login:user:";
}

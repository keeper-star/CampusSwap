package com.campusswap.utils;

public class RedisConstants {
    /** JWT 白名单：login:jwt:<jti> -> userId，TTL 由 TOKEN_TIME 控制，登出/封禁时删除 */
    public static final String JWT_KEY="login:jwt:";
    public static final String CATEGORY_KEY="category:";
    public static final String USER_KEY="login:user:";
    public static final String FAVORITE_KEY="favorite:";
    public static final String COMMODITY_KEY="commodity:";
    public static final String MY_COMMODITY_KEY="mycommodity:";
    public static final String COMMODITY_LOCK="commodity:lock:";
    public static final String ORDER_KEY="trade:";
    public static final String ORDER_DETAIL_KEY="trade:detail:";
    public static final String ORDER_LIST_KEY="trade:list:";
    public static final String FAVORITE_LOCK="favorite:lock:";
    public static final String CANCEL_FAVORITE_LOCK="cancel:favorite:lock:";
    public static final String ORDER_TASK_LOCK="order:task:lock:";
    public static final Long COMMODITY_LOCK_TIME = 3L;
    public static final Long ORDER_TASK_LOCK_TIME = 9L;
    public static final Long ORDER_TASK_LOCK_TIME_UNCONFIRMED = 1079L;
    public static final Long COMMODITY_LOCK_NULL_TIME = 5L;
    public static final Long FAVORITE_LOCK_TIME = 1L;
    public static final Long CANCEL_FAVORITE_LOCK_TIME = 1L;
    public static final Long ORDER_TIME = 30L;
    public static final  Long TOKEN_TIME=60L;
    public static final Long COMMODITY_TIME =30L;
    public static final Long CATEGORY_TIME = 30L;
    public static final Long FAVORITE_TIME = 30L;
}
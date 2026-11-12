package com.campusswap.Utils;

public class BaseContext {

        private static final ThreadLocal<Long> userIdHolder = new ThreadLocal<>();
        private static final ThreadLocal<String> tokenHolder = new ThreadLocal<>();

        // userId
        public static void saveUserId(Long userId) { userIdHolder.set(userId); }
        public static Long getUserId() { return userIdHolder.get(); }

        // token
        public static void saveToken(String token) { tokenHolder.set(token); }
        public static String getToken() { return tokenHolder.get(); }

        // 清理（两个都清）
        public static void close() {
            userIdHolder.remove();
            tokenHolder.remove();
        }

}

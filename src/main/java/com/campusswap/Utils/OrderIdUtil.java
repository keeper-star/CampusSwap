package com.campusswap.Utils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

public class OrderIdUtil {

    private static final String PREFIX = "SC";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final int RANDOM_BITS = 4;
    private static final int RANDOM_MAX = (int) Math.pow(10, RANDOM_BITS) - 1;

    public static String generateOrderId(LocalDate now) {
        int random = ThreadLocalRandom.current().nextInt(RANDOM_MAX + 1);
        String seq = String.format("%0" + RANDOM_BITS + "d", random);
        return PREFIX + now.format(FORMATTER) + seq;
    }
}
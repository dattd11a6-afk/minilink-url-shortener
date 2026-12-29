package com.minilink.util;

public final class Base62Util {
    private static final String ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int BASE = ALPHABET.length();

    private Base62Util() {}

    public static String encode(long id) {
        if (id < 0) {
            throw new IllegalArgumentException("ID không được âm: " + id);
        }
        if (id == 0) {
            return String.valueOf(ALPHABET.charAt(0));
        }
        StringBuilder sb = new StringBuilder();
        while (id > 0) {
            sb.append(ALPHABET.charAt((int) (id % BASE)));
            id /= BASE;
        }
        return sb.reverse().toString();
    }

    public static long decode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Short code không được rỗng");
        }
        long result = 0;
        for (int i = 0; i < code.length(); i++) {
            int index = ALPHABET.indexOf(code.charAt(i));
            if (index == -1) {
                throw new IllegalArgumentException("Ký tự không hợp lệ trong short code: " + code.charAt(i));
            }
            result = result * BASE + index;
        }
        return result;
    }
}
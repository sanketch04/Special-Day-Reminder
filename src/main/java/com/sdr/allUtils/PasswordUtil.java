package com.sdr.allUtils;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public final class PasswordUtil {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder(12);

    private PasswordUtil() {
    }

    public static String hashPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.isEmpty()) {
            throw new IllegalArgumentException("Password is required.");
        }
        return ENCODER.encode(plainPassword);
    }

    public static boolean checkPassword(String plainPassword, String encodedPassword) {
        if (plainPassword == null || encodedPassword == null || !isBcryptHash(encodedPassword)) {
            return false;
        }
        try {
            return ENCODER.matches(plainPassword, encodedPassword);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public static boolean isBcryptHash(String value) {
        return value != null && value.matches("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");
    }
}

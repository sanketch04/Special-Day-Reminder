package com.sdr.allUtils;

import java.security.SecureRandom;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public final class OtpUtil {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final BCryptPasswordEncoder OTP_ENCODER = new BCryptPasswordEncoder(10);

    private OtpUtil() {
    }

    public static String generateOtp() {
        return String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }

    public static String hashOtp(String otp) {
        return OTP_ENCODER.encode(otp);
    }

    public static boolean matchesOtp(String otp, String encodedOtp) {
        return otp != null && encodedOtp != null && OTP_ENCODER.matches(otp, encodedOtp);
    }
}

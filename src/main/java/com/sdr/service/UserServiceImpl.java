package com.sdr.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sdr.allUtils.EmailUtil;
import com.sdr.allUtils.OtpUtil;
import com.sdr.allUtils.PasswordUtil;
import com.sdr.dao.UserDAO;
import com.sdr.entity.User;

@Service
@Transactional
public class UserServiceImpl implements UserService {

    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final int MIN_PASSWORD_LENGTH = 12;

    @Autowired
    private UserDAO userDAO;

    @Override
    public void registerUser(User user) {
        if (user == null) {
            throw new IllegalArgumentException("Registration details are required.");
        }
        user.setEmail(normalizeEmail(user.getEmail()));
        validateNewPassword(user.getPassword());
        user.setPassword(PasswordUtil.hashPassword(user.getPassword()));
        userDAO.saveUser(user);
    }

    @Override
    public User login(String email, String rawPassword) {
        if (email == null || email.trim().isEmpty() || rawPassword == null) {
            return null;
        }

        User user = userDAO.getUserByEmail(normalizeEmail(email));
        if (user == null || !PasswordUtil.checkPassword(rawPassword, user.getPassword())) {
            return null;
        }
        return user;
    }

    @Override
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public void verifyOtp(String email, String otp) {
        User user = userDAO.getUserByEmail(normalizeEmail(email));
        if (user == null || user.getResetOtp() == null || user.getOtpExpiry() == null) {
            throw new IllegalArgumentException("Invalid or expired OTP.");
        }

        if (user.getResetOtpAttempts() >= MAX_OTP_ATTEMPTS) {
            user.setResetOtp(null);
            user.setOtpExpiry(null);
            user.setResetOtpVerified(false);
            userDAO.updateUser(user);
            throw new IllegalArgumentException("Too many attempts. Request a new OTP.");
        }

        if (!user.getOtpExpiry().isAfter(LocalDateTime.now())) {
            user.setResetOtp(null);
            user.setOtpExpiry(null);
            user.setResetOtpAttempts(0);
            user.setResetOtpVerified(false);
            userDAO.updateUser(user);
            throw new IllegalArgumentException("Invalid or expired OTP.");
        }

        if (!OtpUtil.matchesOtp(otp, user.getResetOtp())) {
            int attempts = user.getResetOtpAttempts() + 1;
            user.setResetOtpAttempts(attempts);

            if (attempts >= MAX_OTP_ATTEMPTS) {
                user.setResetOtp(null);
                user.setOtpExpiry(null);
                user.setResetOtpVerified(false);
            }

            // Persist failed attempts even though the API returns a validation error.
            userDAO.updateUser(user);
            if (attempts >= MAX_OTP_ATTEMPTS) {
                throw new IllegalArgumentException("Too many attempts. Request a new OTP.");
            }
            throw new IllegalArgumentException("Invalid or expired OTP.");
        }

        // Consume the OTP immediately. It cannot be replayed.
        user.setResetOtp(null);
        user.setOtpExpiry(null);
        user.setResetOtpAttempts(0);
        user.setResetOtpVerified(true);
        userDAO.updateUser(user);
    }

    @Override
    public void resetPassword(String email, String newPassword) {
        User user = userDAO.getUserByEmail(normalizeEmail(email));
        if (user == null || !user.isResetOtpVerified()) {
            throw new IllegalArgumentException("Verify a valid OTP before resetting the password.");
        }

        validateNewPassword(newPassword);
        user.setPassword(PasswordUtil.hashPassword(newPassword));
        user.setResetOtp(null);
        user.setOtpExpiry(null);
        user.setResetOtpVerified(false);
        user.setResetOtpAttempts(0);
        userDAO.updateUser(user);
    }

    @Override
    public User getUserByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        return userDAO.getUserByEmail(normalizeEmail(email));
    }

    @Override
    public void updateUser(User user) {
        userDAO.updateUser(user);
    }

    @Override
    public boolean sendOtp(String email) {
        User user = userDAO.getUserByEmail(normalizeEmail(email));
        if (user == null) {
            return false;
        }

        String otp = OtpUtil.generateOtp();
        user.setResetOtp(OtpUtil.hashOtp(otp));
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(5));
        user.setResetOtpVerified(false);
        user.setResetOtpAttempts(0);
        userDAO.updateUser(user);

        // EmailUtil fails closed when SMTP is not configured or delivery fails.
        // The surrounding transaction rolls back the OTP update on failure.
        EmailUtil.sendOtpEmail(user.getEmail(), otp);
        return true;
    }

    public boolean emailExists(String email) {
        return userDAO.getUserByEmail(normalizeEmail(email)) != null;
    }

    @Override
    public List<User> getAllUsers() {
        return userDAO.getAllUsers();
    }

    @Override
    public boolean sendEmailVerificationOtp(String email, HttpSession session) {
        String normalizedEmail = normalizeEmail(email);
        if (userDAO.getUserByEmail(normalizedEmail) != null) {
            return false;
        }

        String otp = OtpUtil.generateOtp();
        session.setAttribute("REG_EMAIL", normalizedEmail);
        session.setAttribute("REG_OTP", otp);
        session.setAttribute("REG_OTP_EXPIRY", LocalDateTime.now().plusMinutes(5));
        session.setAttribute("REG_OTP_ATTEMPTS", 0);

        try {
            EmailUtil.sendOtpEmail(normalizedEmail, otp);
        } catch (RuntimeException ex) {
            clearRegistrationOtp(session);
            throw ex;
        }
        return true;
    }

    @Override
    public void verifyEmailOtp(String email, String otp, HttpSession session) {
        String normalizedEmail = normalizeEmail(email);
        String sessionEmail = (String) session.getAttribute("REG_EMAIL");
        String sessionOtp = (String) session.getAttribute("REG_OTP");
        LocalDateTime expiry = (LocalDateTime) session.getAttribute("REG_OTP_EXPIRY");
        Integer attempts = (Integer) session.getAttribute("REG_OTP_ATTEMPTS");
        int currentAttempts = attempts == null ? 0 : attempts;

        if (currentAttempts >= MAX_OTP_ATTEMPTS) {
            clearRegistrationOtp(session);
            throw new IllegalArgumentException("Too many invalid attempts. Request a new OTP.");
        }

        if (sessionEmail == null || !sessionEmail.equals(normalizedEmail)
                || sessionOtp == null || expiry == null
                || !expiry.isAfter(LocalDateTime.now())) {
            clearRegistrationOtp(session);
            throw new IllegalArgumentException("Invalid or expired OTP. Request a new one.");
        }

        if (!sessionOtp.equals(otp)) {
            currentAttempts++;
            session.setAttribute("REG_OTP_ATTEMPTS", currentAttempts);
            if (currentAttempts >= MAX_OTP_ATTEMPTS) {
                clearRegistrationOtp(session);
                throw new IllegalArgumentException("Too many invalid attempts. Request a new OTP.");
            }
            throw new IllegalArgumentException("Invalid OTP.");
        }

        session.setAttribute("EMAIL_VERIFIED", true);
        session.setAttribute("EMAIL_VERIFIED_EMAIL", normalizedEmail);
        clearRegistrationOtp(session);
    }

    @Override
    public List<User> getVerifiedUsers() {
        return userDAO.getVerifiedUsers();
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("A valid email address is required.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static void validateNewPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH
                || password.length() > 72) {
            throw new IllegalArgumentException(
                    "Password must contain between 12 and 72 characters.");
        }
    }

    private static void clearRegistrationOtp(HttpSession session) {
        session.removeAttribute("REG_EMAIL");
        session.removeAttribute("REG_OTP");
        session.removeAttribute("REG_OTP_EXPIRY");
        session.removeAttribute("REG_OTP_ATTEMPTS");
    }
}

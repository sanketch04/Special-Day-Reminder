package com.sdr.controller;

import java.io.IOException;
import java.util.Locale;
import java.time.LocalDateTime;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import javax.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import com.sdr.allUtils.ProfileImageUtil;
import com.sdr.entity.User;
import com.sdr.service.UserService;

@Controller
public class AuthController {

    @Autowired
    private UserService userService;

    @GetMapping("/")
    public String start() {
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @PostMapping("/login")
    public String loginUser(
            @RequestParam String email,
            @RequestParam String password,
            HttpServletRequest request,
            HttpSession session,
            Model model) {

        User user = userService.login(email, password);
        if (user == null) {
            // Use one response for unknown accounts and incorrect passwords.
            model.addAttribute("error", "Invalid email or password.");
            return "login";
        }

        request.changeSessionId();
        session.setAttribute("loggedUser", user);
        return "redirect:/dashboard";
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordPage() {
        return "forgot-password";
    }

    @PostMapping("/send-otp")
    public String sendForgotOtp(@RequestParam String email, Model model) {
        try {
            userService.sendOtp(email);
        } catch (RuntimeException ex) {
            // Do not expose account existence or internal SMTP details.
        }
        model.addAttribute("email", email);
        model.addAttribute("message",
                "If an account exists for this email, a verification code has been sent.");
        return "verify-otp";
    }

    @PostMapping("/verify-otp")
    public String verifyForgotOtp(
            @RequestParam String email,
            @RequestParam String otp,
            @RequestParam String confirmOtp,
            HttpServletRequest request,
            HttpSession session,
            Model model) {

        if (!otp.equals(confirmOtp)) {
            model.addAttribute("error", "OTP does not match.");
            model.addAttribute("email", email);
            return "verify-otp";
        }

        try {
            userService.verifyOtp(email, otp);
            request.changeSessionId();
            session.setAttribute("RESET_VERIFIED_EMAIL", normalizeEmail(email));
            session.setAttribute("RESET_VERIFIED_AT", LocalDateTime.now());
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("email", email);
            return "verify-otp";
        }

        model.addAttribute("email", email);
        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String resetPassword(
            @RequestParam String email,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            HttpSession session,
            Model model) {

        String verifiedEmail = (String) session.getAttribute("RESET_VERIFIED_EMAIL");
        LocalDateTime verifiedAt = (LocalDateTime) session.getAttribute("RESET_VERIFIED_AT");
        if (verifiedEmail == null || verifiedAt == null
                || !verifiedAt.isAfter(LocalDateTime.now().minusMinutes(10))
                || !verifiedEmail.equals(normalizeEmail(email))) {
            session.removeAttribute("RESET_VERIFIED_EMAIL");
            session.removeAttribute("RESET_VERIFIED_AT");
            model.addAttribute("error", "Verify a valid OTP before resetting the password.");
            model.addAttribute("email", email);
            return "forgot-password";
        }

        if (!newPassword.equals(confirmPassword)) {
            model.addAttribute("error", "Passwords do not match.");
            model.addAttribute("email", email);
            return "reset-password";
        }

        try {
            userService.resetPassword(email, newPassword);
            session.removeAttribute("RESET_VERIFIED_EMAIL");
            session.removeAttribute("RESET_VERIFIED_AT");
            return "redirect:/login";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("email", email);
            return "reset-password";
        }
    }

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(
            @Valid User user,
            @RequestParam(value = "profileImage", required = false) MultipartFile profileImage,
            HttpServletRequest request,
            HttpSession session,
            Model model) {

        try {
            String normalizedEmail = normalizeEmail(user.getEmail());
            String verifiedEmail = (String) session.getAttribute("EMAIL_VERIFIED_EMAIL");

            if (verifiedEmail == null || !verifiedEmail.equals(normalizedEmail)) {
                model.addAttribute("error", "Please verify this email address first.");
                return "register";
            }

            if (userService.getUserByEmail(normalizedEmail) != null) {
                model.addAttribute("error", "Email already registered.");
                return "register";
            }

            String fileName = ProfileImageUtil.saveImage(
                    profileImage, request, "uploads/profile");
            user.setProfilePhoto(fileName == null ? "default.png" : fileName);

            // These values are controlled by the server, never by form binding.
            user.setId(0);
            user.setEmail(normalizedEmail);
            user.setEmailVerified(true);
            user.setEmailOtp(null);
            user.setEmailOtpExpiry(null);
            user.setResetOtp(null);
            user.setOtpExpiry(null);
            user.setResetOtpVerified(false);

            userService.registerUser(user);

            clearRegistrationVerification(session);
            return "redirect:/login";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            return "register";
        } catch (Exception ex) {
            model.addAttribute("error", "Registration failed. Please try again.");
            return "register";
        }
    }

    @GetMapping("/profile")
    public String profilePage(HttpSession session) {
        if (session.getAttribute("loggedUser") == null) {
            return "redirect:/login";
        }
        return "profile";
    }

    @PostMapping("/update-profile")
    public String updateProfile(
            @RequestParam String phone,
            @RequestParam String state,
            @RequestParam(value = "profileImage", required = false) MultipartFile profileImage,
            HttpSession session,
            HttpServletRequest request,
            Model model) {

        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }

        try {
            if (phone == null || !phone.matches("^[6-9]\\d{9}$")) {
                throw new IllegalArgumentException("Enter a valid 10-digit phone number.");
            }
            if (state == null || !state.trim().matches("^[A-Za-z ]{2,}$")) {
                throw new IllegalArgumentException("Enter a valid state.");
            }

            user.setPhone(phone);
            user.setState(state.trim());

            String fileName = ProfileImageUtil.saveImage(
                    profileImage, request, "uploads/profile");
            if (fileName != null) {
                user.setProfilePhoto(fileName);
            }

            userService.updateUser(user);
            session.setAttribute("loggedUser", user);
            model.addAttribute("success", "Profile updated.");
            return "profile";
        } catch (Exception ex) {
            model.addAttribute("error", ex instanceof IllegalArgumentException
                    ? ex.getMessage() : "Profile update failed.");
            return "profile";
        }
    }

    @PostMapping("/send-register-otp")
    @ResponseBody
    public String sendRegisterOtp(
            @RequestParam String email,
            HttpSession session) {

        try {
            boolean sent = userService.sendEmailVerificationOtp(email, session);
            return sent ? "OTP_SENT" : "ALREADY_REGISTERED";
        } catch (RuntimeException ex) {
            return "OTP_SEND_FAILED";
        }
    }

    @PostMapping("/verify-register-otp")
    @ResponseBody
    public String verifyRegisterOtp(
            @RequestParam String email,
            @RequestParam String otp,
            HttpSession session) {

        try {
            userService.verifyEmailOtp(email, otp, session);
            return "VERIFIED";
        } catch (IllegalArgumentException ex) {
            return ex.getMessage();
        }
    }

    @GetMapping("/reminder-file")
    public String reminder(HttpSession session) {
        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return "redirect:/login";
        }
        return "reminder";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static void clearRegistrationVerification(HttpSession session) {
        session.removeAttribute("EMAIL_VERIFIED");
        session.removeAttribute("EMAIL_VERIFIED_EMAIL");
        session.removeAttribute("REG_EMAIL");
        session.removeAttribute("REG_OTP");
        session.removeAttribute("REG_OTP_EXPIRY");
        session.removeAttribute("REG_OTP_ATTEMPTS");
    }
}

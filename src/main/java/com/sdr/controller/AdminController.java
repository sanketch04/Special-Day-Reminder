package com.sdr.controller;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.sdr.allUtils.ProfileImageUtil;
import com.sdr.entity.Admin;
import com.sdr.entity.DayPlanner;
import com.sdr.entity.User;
import com.sdr.service.AdminService;
import com.sdr.service.DayPlannerService;
import com.sdr.service.UserService;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private static final List<String> ALLOWED_MONTHS = Arrays.asList(
            "january", "feb", "march", "april", "may", "june",
            "july", "august", "sept", "october", "november", "december");

    @Autowired
    private AdminService adminService;

    @Autowired
    private DayPlannerService dayPlanner;

    @Autowired
    private UserService userService;

    @GetMapping("/login")
    public String loginPage() {
        return "admin-login";
    }

    @PostMapping("/login")
    public String adminLogin(
            @RequestParam String email,
            @RequestParam String password,
            HttpServletRequest request,
            HttpSession session,
            Model model) {

        Admin admin = adminService.login(email, password);
        if (admin == null) {
            model.addAttribute("error", "Invalid email or password.");
            return "admin-login";
        }

        request.changeSessionId();
        session.setAttribute("loggedAdmin", admin);
        return "redirect:/admin/dashboard";
    }

    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }

        model.addAttribute("tUser", adminService.countUsers());
        model.addAttribute("tEvents", adminService.countEvents());
        model.addAttribute("tEmail", adminService.countScheduledEmail());
        model.addAttribute("tAevents", adminService.countAdminEvents());
        model.addAttribute("tDayPlanned", adminService.countDayPlanner());
        return "admin-dashboard";
    }

    @GetMapping("/eventsAdmin")
    public String adminEvents(HttpSession session) {
        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        return "admin-events";
    }

    @GetMapping("/eventsAdminList")
    public String adminEventsList(Model model, HttpSession session) {
        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        model.addAttribute("events", adminService.getAll());
        return "admin-event-list";
    }

    @GetMapping("/analytics")
    public String analyticsPage(HttpSession session, Model model) {
        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }

        model.addAttribute("tUser", adminService.countUsers());
        model.addAttribute("tEvents", adminService.countEvents());
        model.addAttribute("tEmail", adminService.countScheduledEmail());
        model.addAttribute("tAevents", adminService.countAdminEvents());
        model.addAttribute("tDayPlanned", adminService.countDayPlanner());
        return "admin-analytics";
    }

    @GetMapping("/dayPlanned")
    public String dayPlanned(Model model, HttpSession session) {
        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        List<DayPlanner> dayPlan = dayPlanner.getDayPlanned();
        model.addAttribute("dayPlan", dayPlan);
        return "dayPlanned";
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model) {
        Admin admin = (Admin) session.getAttribute("loggedAdmin");
        if (admin == null) {
            return "redirect:/admin/login";
        }
        model.addAttribute("ADMIN_LOGGED_IN", admin);
        return "admin-profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(
            @RequestParam("name") String name,
            @RequestParam(value = "photo", required = false) MultipartFile photo,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Admin admin = (Admin) session.getAttribute("loggedAdmin");
        if (admin == null) {
            return "redirect:/admin/login";
        }

        try {
            if (name == null || name.trim().length() < 2 || name.trim().length() > 60) {
                throw new IllegalArgumentException("Name must contain 2 to 60 characters.");
            }
            admin.setName(name.trim());

            String fileName = ProfileImageUtil.saveImage(photo, request, "uploads/admin");
            if (fileName != null) {
                admin.setProfilePhoto(fileName);
            }

            adminService.update(admin);
            session.setAttribute("loggedAdmin", admin);
            redirectAttributes.addFlashAttribute("success", "Profile updated successfully.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error",
                    ex instanceof IllegalArgumentException ? ex.getMessage() : "Profile update failed.");
        }

        return "redirect:/admin/profile";
    }

    @GetMapping("/users")
    public String viewUsers(HttpSession session, Model model) {
        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        List<User> users = userService.getAllUsers();
        model.addAttribute("users", users);
        return "admin-users";
    }

    @GetMapping("/upload-festival")
    public String festivLadminAdd(HttpSession session) {
        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        return "admin-festival-upload";
    }

    @PostMapping("/festival/upload")
    public String uploadFestivalImages(
            @RequestParam String month,
            @RequestParam MultipartFile[] images,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }

        String normalizedMonth = month == null ? "" : month.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_MONTHS.contains(normalizedMonth) || images == null || images.length == 0) {
            redirectAttributes.addFlashAttribute("error", "Select a valid month and at least one image.");
            return "redirect:/admin/upload-festival";
        }

        try {
            for (MultipartFile image : images) {
                ProfileImageUtil.saveImage(image, request, "assets/festivals/" + normalizedMonth);
            }
            redirectAttributes.addFlashAttribute("success", "Festival images uploaded.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error",
                    ex instanceof IllegalArgumentException ? ex.getMessage() : "Image upload failed.");
        }
        return "redirect:/admin/upload-festival";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/admin/login";
    }

    private boolean isAdminLoggedIn(HttpSession session) {
        return session.getAttribute("loggedAdmin") instanceof Admin;
    }
}

package com.sdr.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.sdr.entity.DayPlanner;
import com.sdr.entity.User;
import com.sdr.service.DayPlannerService;

@Controller
@RequestMapping("/planner")
public class DayPlannerController {

    @Autowired
    private DayPlannerService service;

    @GetMapping
    public String todayPlanner(HttpSession session, Model model) {
        User user = currentUser(session);
        if (user == null) {
            return "redirect:/login";
        }

        LocalDate today = LocalDate.now();
        model.addAttribute("plans", service.getPlans(user.getId(), today));
        model.addAttribute("planDate", today);
        return "day-planner";
    }

    @GetMapping("/{date}")
    public String viewPlanner(
            @PathVariable String date,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        User user = currentUser(session);
        if (user == null) {
            return "redirect:/login";
        }

        final LocalDate planDate;
        try {
            planDate = LocalDate.parse(date);
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", "Choose a valid planner date.");
            return "redirect:/planner";
        }

        model.addAttribute("plans", service.getPlans(user.getId(), planDate));
        model.addAttribute("planDate", planDate);
        return "day-planner";
    }

    @PostMapping("/add")
    public String addPlan(
            @ModelAttribute DayPlanner submitted,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        User user = currentUser(session);
        if (user == null) {
            return "redirect:/login";
        }

        if (submitted == null
                || submitted.getPlanDate() == null
                || submitted.getStartTime() == null
                || submitted.getEndTime() == null
                || !submitted.getEndTime().isAfter(submitted.getStartTime())
                || submitted.getTitle() == null
                || submitted.getTitle().trim().isEmpty()
                || submitted.getTitle().trim().length() > 120
                || (submitted.getDescription() != null
                    && submitted.getDescription().length() > 2000)) {
            redirectAttributes.addFlashAttribute("error", "Enter valid plan details and times.");
            return "redirect:/planner";
        }

        // Build a new entity from allowed form fields; ignore submitted IDs,
        // user IDs, status and notification flags.
        DayPlanner plan = new DayPlanner();
        plan.setPlanDate(submitted.getPlanDate());
        plan.setStartTime(submitted.getStartTime());
        plan.setEndTime(submitted.getEndTime());
        plan.setTitle(submitted.getTitle().trim());
        plan.setDescription(submitted.getDescription());
        plan.setUser(user);
        plan.setStatus("UPCOMING");
        plan.setNotifiedStart(false);
        plan.setNotifiedEnd(false);
        plan.setNotifiedUi(false);
        plan.setUiNotified(false);

        service.addPlan(plan);
        return "redirect:/planner/" + plan.getPlanDate() + "?saved=true";
    }

    /**
     * Polling updates the uiNotified flag, so this must be a CSRF-protected POST.
     */
    @PostMapping("/notifications")
    @ResponseBody
    public ResponseEntity<List<DayPlanner>> getNotifications(HttpSession session) {
        User user = currentUser(session);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.emptyList());
        }

        List<DayPlanner> list = service.getRecentlyUpdatedPlans(user.getId());
        list.forEach(plan -> {
            plan.setUiNotified(true);
            service.update(plan);
        });

        return ResponseEntity.ok(list);
    }

    private User currentUser(HttpSession session) {
        Object value = session.getAttribute("loggedUser");
        return value instanceof User ? (User) value : null;
    }
}

package com.sdr.controller;

import com.sdr.entity.Admin;
import com.sdr.entity.AdminEvent;
import com.sdr.entity.Event;
import com.sdr.entity.User;
import com.sdr.service.AdminEventService;
import com.sdr.service.EventService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import javax.servlet.http.HttpSession;

@Controller
@RequestMapping("/admin")
public class AdminEventController {

    @Autowired
    private EventService eventService;

    @Autowired
    private AdminEventService adminEventService;

    @GetMapping("/events")
    public String adminEvents(Model model, HttpSession session) {
        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        model.addAttribute("events", adminEventService.getAll());
        return "admin-events";
    }

    @PostMapping("/events/save")
    public String createAdminEvent(
            @RequestParam String title,
            @RequestParam int eventDay,
            @RequestParam int eventMonth,
            @RequestParam(required = false) String description,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        if (title == null || title.trim().isEmpty() || title.trim().length() > 120
                || eventDay < 1 || eventDay > 31
                || eventMonth < 1 || eventMonth > 12
                || (description != null && description.length() > 5000)) {
            redirectAttributes.addFlashAttribute("error", "Enter valid event details.");
            return "redirect:/admin/eventsAdmin";
        }

        AdminEvent event = new AdminEvent();
        event.setTitle(title.trim());
        event.setDescription(description == null ? "" : description.trim());
        event.setEventDay(eventDay);
        event.setEventMonth(eventMonth);
        event.setActive(true);
        adminEventService.save(event);

        redirectAttributes.addFlashAttribute("success", "Admin event created successfully.");
        return "redirect:/admin/eventsAdminList";
    }

    @PostMapping("/events/delete/{id}")
    public String delete(@PathVariable int id, HttpSession session) {
        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        adminEventService.delete(id);
        return "redirect:/admin/eventsAdminList";
    }


    @GetMapping("/api/events")
    @ResponseBody
    public List<AdminEvent> calendarEvents(
            @RequestParam int month,
            HttpSession session) {
        boolean authenticated = isAdminLoggedIn(session)
                || session.getAttribute("loggedUser") instanceof User;
        if (!authenticated || month < 1 || month > 12) {
            return Collections.emptyList();
        }
        return adminEventService.getByMonth(month);
    }

    @GetMapping("/events/edit/{id}")
    public String editEvent(
            @PathVariable int id,
            Model model,
            HttpSession session) {

        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }

        AdminEvent event = adminEventService.getById(id);
        if (event == null) {
            return "redirect:/admin/eventsAdminList";
        }

        model.addAttribute("event", event);
        return "adminEditEvent";
    }

    @PostMapping("/eventsUpdate")
    public String updateEvent(
            AdminEvent submitted,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!isAdminLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        if (submitted == null || submitted.getId() <= 0
                || submitted.getEventDay() < 1 || submitted.getEventDay() > 31
                || submitted.getEventMonth() < 1 || submitted.getEventMonth() > 12
                || submitted.getTitle() == null || submitted.getTitle().trim().isEmpty()
                || submitted.getTitle().trim().length() > 120
                || submitted.getDescription() == null || submitted.getDescription().length() > 5000) {
            redirectAttributes.addFlashAttribute("error", "Invalid event details.");
            return "redirect:/admin/eventsAdminList";
        }

        AdminEvent existing = adminEventService.getById(submitted.getId());
        if (existing == null) {
            redirectAttributes.addFlashAttribute("error", "Event not found.");
            return "redirect:/admin/eventsAdminList";
        }

        // Update only editable fields on the existing server-loaded entity.
        existing.setTitle(submitted.getTitle().trim());
        existing.setDescription(submitted.getDescription());
        existing.setEventDay(submitted.getEventDay());
        existing.setEventMonth(submitted.getEventMonth());
        adminEventService.update(existing);

        redirectAttributes.addFlashAttribute("success", "Event updated successfully.");
        return "redirect:/admin/eventsAdminList";
    }

    private boolean isAdminLoggedIn(HttpSession session) {
        return session.getAttribute("loggedAdmin") instanceof Admin;
    }
}

package com.sdr.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.regex.Pattern;

import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.sdr.entity.Event;
import com.sdr.entity.ScheduledEmail;
import com.sdr.entity.User;
import com.sdr.service.EventService;
import com.sdr.service.ScheduledEmailService;

@Controller
@RequestMapping("/event")
public class EventController {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Autowired
    private EventService eventService;

    @Autowired
    private ScheduledEmailService scheduledEmailService;

    @GetMapping("/add")
    public String addEventPage(HttpSession session) {
        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return "redirect:/login";
        }
        return "addEvent";
    }

    @PostMapping("/save")
    public String saveEvent(@ModelAttribute Event submitted, HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }

        if (submitted.getTitle() == null || submitted.getTitle().trim().isEmpty()
                || submitted.getTitle().trim().length() > 120
                || submitted.getDescription() == null
                || submitted.getDescription().length() > 5000) {
            model.addAttribute("error", "Enter a valid event title and description.");
            return "addEvent";
        }

        // Never accept a submitted user reference. Updates must belong to this user.
        if (submitted.getId() > 0) {
            Event existing = eventService.getEventById(submitted.getId());
            if (!isOwner(existing, user)) {
                return "redirect:/access-denied";
            }
            existing.setTitle(submitted.getTitle().trim());
            existing.setDescription(submitted.getDescription());
            existing.setEventDate(submitted.getEventDate());
            existing.setCategory(submitted.getCategory());
            existing.setReminderDaysBefore(submitted.getReminderDaysBefore());
            eventService.saveEvent(existing);
        } else {
            submitted.setId(0);
            submitted.setTitle(submitted.getTitle().trim());
            submitted.setUser(user);
            eventService.saveEvent(submitted);
        }

        return "redirect:/event/list?updated=true";
    }

    @PostMapping("/save-ajax")
    @ResponseBody
    public String saveEventAjax(
            @RequestParam String eventDate,
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam(required = false, defaultValue = "false") boolean enableEmail,
            @RequestParam(required = false) String receiverEmail,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate sendDate,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "HH:mm") LocalTime sendTime,
            HttpSession session) {

        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "NOT_LOGGED_IN";
        }
        if (title == null || title.trim().isEmpty() || title.trim().length() > 120
                || description == null || description.length() > 5000) {
            return "INVALID_INPUT";
        }

        final LocalDate parsedEventDate;
        try {
            parsedEventDate = LocalDate.parse(eventDate);
        } catch (RuntimeException ex) {
            return "INVALID_INPUT";
        }

        if (enableEmail && (receiverEmail == null
                || !EMAIL_PATTERN.matcher(receiverEmail.trim()).matches()
                || sendDate == null || sendTime == null)) {
            return "INVALID_EMAIL_SCHEDULE";
        }

        Event event = new Event();
        event.setEventDate(parsedEventDate);
        event.setTitle(title.trim());
        event.setDescription(description);
        event.setUser(user);
        eventService.saveEvent(event);

        if (enableEmail) {
            ScheduledEmail email = new ScheduledEmail();
            email.setEventInfo(title.trim());
            email.setReceiverEmail(receiverEmail.trim());
            email.setMessage(description);
            email.setSendDate(sendDate);
            email.setSendTime(sendTime);
            email.setUser(user);
            email.setSent(false);
            scheduledEmailService.save(email);
        }

        return "SUCCESS";
    }

    @GetMapping("/list")
    public String listEvents(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }
        model.addAttribute("events", eventService.getEventsByUser(user.getId()));
        return "viewEvents";
    }

    @PostMapping("/delete/{id}")
    public String deleteEvent(@PathVariable int id, HttpSession session) {
        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }

        Event event = eventService.getEventById(id);
        if (!isOwner(event, user)) {
            return "redirect:/access-denied";
        }

        eventService.deleteEvent(id);
        return "redirect:/event/list";
    }

    @GetMapping("/edit/{id}")
    public String editEvent(
            @PathVariable int id,
            HttpSession session,
            Model model) {
        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }

        Event event = eventService.getEventById(id);
        if (!isOwner(event, user)) {
            return "redirect:/access-denied";
        }

        model.addAttribute("event", event);
        return "editEvent";
    }

    private boolean isOwner(Event event, User user) {
        return event != null && event.getUser() != null
                && event.getUser().getId() == user.getId();
    }
}

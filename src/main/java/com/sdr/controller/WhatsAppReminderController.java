package com.sdr.controller;

import com.sdr.dao.WhatsAppReminderDao;
import com.sdr.entity.WhatsAppReminder;
import com.sdr.entity.User;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.regex.Pattern;

import javax.servlet.http.HttpSession;

@Controller
@RequestMapping("/whatsapp")
public class WhatsAppReminderController {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[1-9]\\d{7,14}$");

    @Autowired
    private WhatsAppReminderDao reminderDao;

    @GetMapping("/add")
    public ModelAndView openForm(HttpSession session) {
        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return new ModelAndView("redirect:/login");
        }
        return new ModelAndView("add-whatsapp-reminder");
    }

    @PostMapping("/save")
    public ModelAndView saveReminder(
            @RequestParam String eventName,
            @RequestParam String category,
            @RequestParam String message,
            @RequestParam(required = false) String whatsappNumber,
            @RequestParam(required = false) String email,
            @RequestParam String eventDate,
            @RequestParam String eventTime,
            @RequestParam(required = false) String sendWhatsApp,
            @RequestParam(required = false) String sendEmail,
            HttpSession session) {

        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return new ModelAndView("redirect:/login");
        }

        if (eventName == null || eventName.trim().isEmpty() || eventName.trim().length() > 120
                || category == null || category.trim().isEmpty() || category.trim().length() > 60
                || message == null || message.trim().isEmpty() || message.length() > 5000) {
            return errorPage("Enter valid reminder details.");
        }

        boolean useWhatsApp = sendWhatsApp != null;
        boolean useEmail = sendEmail != null;
        if (!useWhatsApp && !useEmail) {
            return errorPage("Select at least one reminder channel.");
        }
        if (useWhatsApp && (whatsappNumber == null
                || !PHONE_PATTERN.matcher(whatsappNumber.trim()).matches())) {
            return errorPage("Enter a valid WhatsApp number.");
        }
        if (useEmail && (email == null
                || !email.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            return errorPage("Enter a valid email address.");
        }

        final LocalDate date;
        final LocalTime time;
        try {
            date = LocalDate.parse(eventDate);
            time = LocalTime.parse(eventTime);
        } catch (RuntimeException ex) {
            return errorPage("Enter a valid event date and time.");
        }

        WhatsAppReminder reminder = new WhatsAppReminder();
        reminder.setEventName(eventName.trim());
        reminder.setCategory(category.trim());
        reminder.setMessage(message);
        reminder.setWhatsappNumber(useWhatsApp ? whatsappNumber.trim() : null);
        reminder.setEmail(useEmail ? email.trim() : null);
        reminder.setEventDate(date);
        reminder.setEventTime(time);
        reminder.setSendWhatsApp(useWhatsApp);
        reminder.setSendEmail(useEmail);

        reminderDao.save(reminder);

        ModelAndView mv = new ModelAndView("whatsapp-success");
        mv.addObject("msg", "Reminder Scheduled Successfully!");
        return mv;
    }

    private ModelAndView errorPage(String message) {
        ModelAndView mv = new ModelAndView("add-whatsapp-reminder");
        mv.addObject("error", message);
        return mv;
    }
}

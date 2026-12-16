package com.sdr.controller;

import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.sdr.entity.ScheduledEmail;
import com.sdr.entity.User;
import com.sdr.service.ScheduledEmailService;

@Controller
@RequestMapping("/email")
public class ScheduledEmailController {

    @Autowired
    private ScheduledEmailService service;

    @GetMapping("/schedule")
    public String showScheduleForm(HttpSession session) {
        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return "redirect:/login";
        }
        return "sendEmail";
    }

    @PostMapping("/schedule")
    public String scheduleEmail(
            @ModelAttribute ScheduledEmail email,
            HttpSession session,
            Model model) {

        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }

        if (email.getReceiverEmail() == null || email.getReceiverEmail().trim().isEmpty()
                || email.getEventInfo() == null || email.getEventInfo().trim().isEmpty()
                || email.getMessage() == null || email.getMessage().length() > 5000
                || email.getSendDate() == null || email.getSendTime() == null) {
            model.addAttribute("error", "Complete all required email schedule fields.");
            return "sendEmail";
        }

        email.setId(0);
        email.setUser(user);
        email.setSent(false);
        service.save(email);
        return "redirect:/email/list";
    }

    @GetMapping("/success")
    public String success(HttpSession session) {
        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return "redirect:/login";
        }
        return "emailScheduled";
    }

    @GetMapping("/list")
    public String listEmails(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }

        model.addAttribute("emails", service.getAllByUser(user.getId()));
        return "scheduledEmailList";
    }

    @GetMapping("/edit/{id}")
    public String edit(
            @PathVariable int id,
            HttpSession session,
            Model model) {

        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }

        ScheduledEmail email = service.getById(id);
        if (!isOwner(email, user)) {
            return "redirect:/access-denied";
        }
        if (email.isSent()) {
            return "redirect:/email/list";
        }

        model.addAttribute("email", email);
        return "editScheduledEmail";
    }

    @PostMapping("/update")
    public String update(
            @ModelAttribute ScheduledEmail submitted,
            HttpSession session) {

        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }

        ScheduledEmail existing = service.getById(submitted.getId());
        if (!isOwner(existing, user)) {
            return "redirect:/access-denied";
        }
        if (existing.isSent()) {
            return "redirect:/email/list";
        }

        if (submitted.getReceiverEmail() == null || submitted.getReceiverEmail().trim().isEmpty()
                || submitted.getEventInfo() == null || submitted.getEventInfo().trim().isEmpty()
                || submitted.getMessage() == null || submitted.getMessage().length() > 5000
                || submitted.getSendDate() == null || submitted.getSendTime() == null) {
            return "redirect:/email/edit/" + submitted.getId();
        }

        // Preserve the server-owned identity, user and sent state.
        existing.setEventInfo(submitted.getEventInfo().trim());
        existing.setReceiverEmail(submitted.getReceiverEmail().trim());
        existing.setMessage(submitted.getMessage());
        existing.setSendDate(submitted.getSendDate());
        existing.setSendTime(submitted.getSendTime());
        service.update(existing);
        return "redirect:/email/list";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable int id, HttpSession session) {
        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            return "redirect:/login";
        }

        ScheduledEmail email = service.getById(id);
        if (!isOwner(email, user)) {
            return "redirect:/access-denied";
        }

        service.delete(id);
        return "redirect:/email/list";
    }


    private boolean isOwner(ScheduledEmail email, User user) {
        return email != null && email.getUser() != null
                && email.getUser().getId() == user.getId();
    }
}

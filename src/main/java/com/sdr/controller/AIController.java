package com.sdr.controller;

import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.sdr.ai.OpenAIService;
import com.sdr.entity.User;

@Controller
@RequestMapping("/OpenAI")
public class AIController {

    private static final int MAX_CHAT_LENGTH = 4000;

    @Autowired
    private OpenAIService openAIService;

    @GetMapping("/ai-chat")
    public String aiPage(HttpSession session) {
        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return "redirect:/login";
        }
        return "ai-chat";
    }

    @PostMapping("/ai/generate")
    public String generate(
            @RequestParam String event,
            @RequestParam String name,
            @RequestParam String relationship,
            @RequestParam String tone,
            @RequestParam String length,
            HttpSession session,
            Model model) {

        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return "redirect:/login";
        }
        if (!validField(event, 100) || !validField(name, 100)
                || !validField(relationship, 100) || !validField(tone, 50)
                || !validField(length, 50)) {
            model.addAttribute("error", "Please provide valid message details.");
            return "ai-chat";
        }

        String message = openAIService.generateMessage(
                event.trim(), name.trim(), relationship.trim(), tone.trim(), length.trim());
        model.addAttribute("generatedMessage", message);
        return "ai-chat";
    }

    @GetMapping("/chat")
    public String chatPage(HttpSession session) {
        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return "redirect:/login";
        }
        return "ai-chat";
    }

    @PostMapping("/chat/send")
    @ResponseBody
    public String chatSend(
            @RequestParam("message") String message,
            HttpSession session) {
        if (!(session.getAttribute("loggedUser") instanceof User)) {
            return "NOT_LOGGED_IN";
        }
        if (message == null || message.trim().isEmpty() || message.length() > MAX_CHAT_LENGTH) {
            return "INVALID_MESSAGE";
        }
        return openAIService.chat(message.trim());
    }

    private boolean validField(String value, int maxLength) {
        return value != null && !value.trim().isEmpty() && value.trim().length() <= maxLength;
    }
}

package com.sdr.allUtils;

import java.util.Properties;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

/**
 * Sends application email using credentials supplied by the deployment environment.
 * Never place SMTP credentials in source control.
 */
public final class EmailUtil {

    private EmailUtil() {
    }

    public static void sendOtpEmail(String toEmail, String otp) {
        send(toEmail, "Special Day Reminder - Verification Code",
                "Your verification code is: " + otp
                + "\n\nThis code is valid for 5 minutes. Do not share it with anyone.");
    }

    public static void sendEventEmail(String toEmail, String subject, String body) {
        send(toEmail, subject, body);
    }

    private static void send(String toEmail, String subject, String body) {
        String username = requiredSetting("SDR_SMTP_USERNAME");
        String password = requiredSetting("SDR_SMTP_PASSWORD");
        String fromEmail = setting("SDR_SMTP_FROM", username);
        String host = setting("SDR_SMTP_HOST", "smtp.gmail.com");
        String port = setting("SDR_SMTP_PORT", "587");

        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.ssl.checkserveridentity", "true");
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", port);
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        Session mailSession = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });

        try {
            InternetAddress recipient = new InternetAddress(toEmail, true);
            recipient.validate();

            Message message = new MimeMessage(mailSession);
            message.setFrom(new InternetAddress(fromEmail, true));
            message.setRecipient(Message.RecipientType.TO, recipient);
            message.setSubject(subject == null ? "" : subject);
            message.setContent(body == null ? "" : body, "text/plain; charset=UTF-8");

            Transport.send(message);
        } catch (MessagingException | IllegalArgumentException ex) {
            // Do not log credentials, OTPs, message bodies, or recipient addresses.
            throw new IllegalStateException("Email delivery failed. Check the SMTP configuration.", ex);
        }
    }

    private static String requiredSetting(String name) {
        String value = setting(name, null);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalStateException("Required SMTP setting is missing: " + name);
        }
        return value.trim();
    }

    private static String setting(String name, String defaultValue) {
        String value = System.getenv(name);
        if (value == null || value.trim().isEmpty()) {
            value = System.getProperty(name, defaultValue);
        }
        return value == null ? null : value.trim();
    }
}

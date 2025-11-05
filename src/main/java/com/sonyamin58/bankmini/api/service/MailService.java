package com.sonyamin58.bankmini.api.service;

import com.sonyamin58.bankmini.api.dto.email.EmailMessage;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender mailSender;

    public MailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendMail(EmailMessage emailMessage) {
        MimeMessage mimeMessage = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, "utf-8"); // true for multipart

        try {
            helper.setTo(emailMessage.getTo());
            helper.setSubject(emailMessage.getSubject());
            helper.setText(emailMessage.getBody(), false); // false for plain text, true for HTML
            helper.setFrom("no-reply@bankmini.com"); // Set your sender email address

            mailSender.send(mimeMessage);
            LOGGER.info("Email sent successfully to: {}", emailMessage.getTo());
        } catch (MessagingException e) {
            LOGGER.error("Failed to send email to {}: {}", emailMessage.getTo(), e.getMessage(), e);
            // Anda bisa melempar exception atau menangani logging lebih lanjut di sini
            throw new RuntimeException("Failed to send email", e);
        }
    }
}

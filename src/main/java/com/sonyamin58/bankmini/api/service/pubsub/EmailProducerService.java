package com.sonyamin58.bankmini.api.service.pubsub;

import com.sonyamin58.bankmini.api.dto.email.EmailMessage;
import com.sonyamin58.bankmini.api.utils.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

@Service
public class EmailProducerService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailProducerService.class);
    private static final String TEMPLATE_PATH = "src/main/resources/templates/email-base.html";
    private static String cachedTemplate;

    private final AmqpTemplate rabbitTemplate;

    public EmailProducerService(AmqpTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Mengirim pesan email ke RabbitMQ untuk diproses secara asinkron.
     * @param message Objek EmailMessage yang berisi detail email.
     */
    public void sendEmailNotification(EmailMessage message) {
        LOGGER.info("Publishing email message to RabbitMQ: {}", message);
        rabbitTemplate.convertAndSend(
                Constants.EMAIL_NOTIFICATION_EXCHANGE,
                Constants.EMAIL_NOTIFICATION_ROUTING_KEY,
                message
        );
        LOGGER.info("Email message published successfully to RabbitMQ.");
    }

    // Metode helper untuk membuat pesan email pendaftaran
    public void sendRegistrationEmail(String toEmail, String username) {
        String subject = "Selamat Datang di Bank Mini, " + username + "!";
        String body = buildHtmlBody(
                subject,
                "Halo " + username + ",",
                "Terima kasih telah mendaftar di Bank Mini. Akun Anda kini aktif.",
                "Mulai kelola keuangan Anda hari ini!"
        );
        sendEmailNotification(new EmailMessage(toEmail, subject, body));
    }

    // Metode helper untuk membuat pesan email notifikasi transfer masuk
    public void sendTransferInNotification(String toEmail, String recipientName, String senderName, String amount, String senderAccountNumber) {
        String subject = "Transfer Dana Masuk ke Rekening Anda";
        String body = buildHtmlBody(
                subject,
                "Halo " + recipientName + ",",
                "Anda telah menerima transfer dana sebesar Rp" + amount + " dari " + senderName + " (Rekening: " + senderAccountNumber + ").",
                "Terima kasih telah menggunakan Bank Mini."
        );
        sendEmailNotification(new EmailMessage(toEmail, subject, body));
    }

    // Metode helper untuk membuat pesan email notifikasi transfer keluar
    public void sendTransferOutNotification(String toEmail, String senderName, String recipientName, String amount, String recipientAccountNumber) {
        String subject = "Notifikasi Transfer Dana Keluar";
        String body = buildHtmlBody(
                subject,
                "Halo " + senderName + ",",
                "Anda telah berhasil melakukan transfer dana sebesar Rp" + amount + " ke " + recipientName + " (Rekening: " + recipientAccountNumber + ").",
                "Terima kasih telah menggunakan Bank Mini."
        );
        sendEmailNotification(new EmailMessage(toEmail, subject, body));
    }

    // Metode helper untuk membuat pesan email notifikasi topup
    public void sendTopUpNotification(String toEmail, String senderName, String amount) {
        String subject = "Notifikasi Topup Dana";
        String body = buildHtmlBody(
                subject,
                "Halo " + senderName + ",",
                "Anda telah berhasil melakukan topup dana sebesar Rp" + amount + ".",
                "Terima kasih telah menggunakan Bank Mini."
        );
        sendEmailNotification(new EmailMessage(toEmail, subject, body));
    }

    // Metode helper untuk membuat pesan email notifikasi withdraw
    public void sendWithdrawNotification(String toEmail, String username, String amount, String method) {
        String subject = "Notifikasi Penarikan Dana";
        String body = buildHtmlBody(
                subject,
                "Halo " + username + ",",
                "Anda telah berhasil melakukan penarikan dana sebesar Rp" + amount + " via " + method + ".",
                "Terima kasih telah menggunakan Bank Mini."
        );
        sendEmailNotification(new EmailMessage(toEmail, subject, body));
    }

    private String buildHtmlBody(String title, String... lines) {
        String template = loadTemplate();
        StringBuilder content = new StringBuilder();
        content.append("<h2 style=\"color:#0F5FFF; margin:0 0 12px 0;\">").append(title).append("</h2>");
        for (String line : lines) {
            content.append("<p style=\"margin:0 0 8px 0; font-size:14px;\">").append(line).append("</p>");
        }
        content.append("<p style=\"margin-top:16px; font-size:14px; color:#444;\">Salam hormat,<br/>Tim Bank Mini</p>");
        return template.replace("{{content}}", content.toString());
    }

    private String loadTemplate() {
        if (cachedTemplate != null) {
            return cachedTemplate;
        }
        try {
            cachedTemplate = Files.readString(Paths.get(TEMPLATE_PATH), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Email template not found at {}, using fallback inline template", TEMPLATE_PATH);
            cachedTemplate = "<html><body style=\\\"font-family:Arial,sans-serif; color:#111;\\\">{{content}}</body></html>";
        }
        return cachedTemplate;
    }
}

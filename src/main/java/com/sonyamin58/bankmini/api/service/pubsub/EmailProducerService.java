package com.sonyamin58.bankmini.api.service.pubsub;

import com.sonyamin58.bankmini.api.dto.email.EmailMessage;
import com.sonyamin58.bankmini.api.utils.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.stereotype.Service;

@Service
public class EmailProducerService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailProducerService.class);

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
        String body = "Halo " + username + ",\n\n"
                + "Terima kasih telah mendaftar di Bank Mini. Akun Anda kini aktif.\n\n"
                + "Mulai kelola keuangan Anda hari ini!\n\n"
                + "Salam hormat,\nTim Bank Mini";
        EmailMessage emailMessage = new EmailMessage(toEmail, subject, body);
        sendEmailNotification(emailMessage);
    }

    // Metode helper untuk membuat pesan email notifikasi transfer masuk
    public void sendTransferInNotification(String toEmail, String recipientName, String senderName, String amount, String senderAccountNumber) {
        String subject = "Transfer Dana Masuk ke Rekening Anda";
        String body = "Halo " + recipientName + ",\n\n"
                + "Anda telah menerima transfer dana sebesar Rp" + amount + " dari " + senderName + " (Rekening: " + senderAccountNumber + ").\n\n"
                + "Terima kasih telah menggunakan Bank Mini.\n\n"
                + "Salam hormat,\nTim Bank Mini";
        EmailMessage emailMessage = new EmailMessage(toEmail, subject, body);
        sendEmailNotification(emailMessage);
    }

    // Metode helper untuk membuat pesan email notifikasi transfer keluar
    public void sendTransferOutNotification(String toEmail, String senderName, String recipientName, String amount, String recipientAccountNumber) {
        String subject = "Notifikasi Transfer Dana Keluar";
        String body = "Halo " + senderName + ",\n\n"
                + "Anda telah berhasil melakukan transfer dana sebesar Rp" + amount + " ke " + recipientName + " (Rekening: " + recipientAccountNumber + ").\n\n"
                + "Terima kasih telah menggunakan Bank Mini.\n\n"
                + "Salam hormat,\nTim Bank Mini";
        EmailMessage emailMessage = new EmailMessage(toEmail, subject, body);
        sendEmailNotification(emailMessage);
    }

    // Metode helper untuk membuat pesan email notifikasi topup
    public void sendTopUpNotification(String toEmail, String senderName, String amount) {
        String subject = "Notifikasi Topup Dana";
        String body = "Halo " + senderName + ",\n\n"
                + "Anda telah berhasil melakukan topup dana sebesar Rp" + amount + ").\n\n"
                + "Terima kasih telah menggunakan Bank Mini.\n\n"
                + "Salam hormat,\nTim Bank Mini";
        EmailMessage emailMessage = new EmailMessage(toEmail, subject, body);
        sendEmailNotification(emailMessage);
    }
}

package com.sonyamin58.bankmini.api.service.pubsub;

import com.sonyamin58.bankmini.api.dto.email.EmailMessage;
import com.sonyamin58.bankmini.api.service.MailService;
import com.sonyamin58.bankmini.api.utils.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class EmailConsumerService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailConsumerService.class);

    private final MailService mailService; // <-- NEW: Inject MailService

    public EmailConsumerService(MailService mailService) { // <-- NEW: Constructor Injection
        this.mailService = mailService;
    }

    @RabbitListener(queues = Constants.EMAIL_NOTIFICATION_QUEUE)
    public void consumeEmailMessage(EmailMessage message) {
        LOGGER.info("Received message from RabbitMQ: {}", message);

        // --- Simulate Email Sending Logic ---
        mailService.sendMail(message);
        // In a real application, you would integrate with a real email service here (e.g., JavaMailSender, SendGrid, Mailgun)
        try {
            LOGGER.info("Simulating email send to: {}", message.getTo());
            LOGGER.info("Subject: {}", message.getSubject());
            LOGGER.info("Body: \n{}", message.getBody());
            // Thread.sleep(5000); // Simulate delay in sending email
            LOGGER.info("Email simulated successfully to {}", message.getTo());
        } catch (Exception e) {
            LOGGER.error("Failed to simulate email send for {}: {}", message.getTo(), e.getMessage());
            // Handle retry logic or dead-letter queueing in production
        }
    }
}

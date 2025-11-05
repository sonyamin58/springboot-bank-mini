package com.sonyamin58.bankmini.api.config;

import com.sonyamin58.bankmini.api.utils.Constants;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    @Bean
    public Queue emailNotificationQueue() {
        // Use the constant
        return new Queue(Constants.EMAIL_NOTIFICATION_QUEUE) {
        };
    }

    @Bean
    public TopicExchange emailNotificationExchange() {
        // Use the constant
        return new TopicExchange(Constants.EMAIL_NOTIFICATION_EXCHANGE);
    }

    @Bean
    public Binding binding() {
        // Use the constants
        return BindingBuilder
                .bind(emailNotificationQueue())
                .to(emailNotificationExchange())
                .with(Constants.EMAIL_NOTIFICATION_ROUTING_KEY);
    }

    @Bean
    public MessageConverter converter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public AmqpTemplate amqpTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(converter());
        return rabbitTemplate;
    }
}

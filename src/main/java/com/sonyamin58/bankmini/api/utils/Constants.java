package com.sonyamin58.bankmini.api.utils;

public final class Constants {

    // Private constructor to prevent instantiation
    private Constants() {
        // Utility class
    }

    // Email Notification Queue
    public static final String EMAIL_NOTIFICATION_QUEUE = "email_notification_queue";
    public static final String EMAIL_NOTIFICATION_EXCHANGE = "email_notification_exchange";
    public static final String EMAIL_NOTIFICATION_ROUTING_KEY = "email_notification_routing_key";

    // You can add more constants here for other queues/exchanges if your application grows
    // public static final String ANOTHER_QUEUE = "another_queue";
    // public static final String ANOTHER_EXCHANGE = "another_exchange";
    // public static final String ANOTHER_ROUTING_KEY = "another_routing_key";
}

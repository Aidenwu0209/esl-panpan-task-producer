package com.aidenwu.eslpanpan.taskproducer.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.rabbit")
public record RabbitMqProperties(
        String commandExchange,
        String commandQueue,
        String commandRoutingKey,
        String taskStatusExchange,
        String taskStatusQueue,
        String taskStatusRoutingKey,
        String deadExchange,
        String deadQueue
) {
}

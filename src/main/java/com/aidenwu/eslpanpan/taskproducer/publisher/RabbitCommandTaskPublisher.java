package com.aidenwu.eslpanpan.taskproducer.publisher;

import com.aidenwu.eslpanpan.taskproducer.config.RabbitMqProperties;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RabbitCommandTaskPublisher implements CommandTaskPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final RabbitMqProperties rabbitMqProperties;

    @Override
    public void publish(JsonNode payload) {
        rabbitTemplate.convertAndSend(
                rabbitMqProperties.commandExchange(),
                rabbitMqProperties.commandRoutingKey(),
                payload
        );
    }
}

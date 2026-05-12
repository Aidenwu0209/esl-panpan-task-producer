package com.aidenwu.eslpanpan.taskproducer.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RabbitMqProperties.class)
public class RabbitMqConfig {

    @Bean
    DirectExchange commandExchange(RabbitMqProperties properties) {
        return new DirectExchange(properties.commandExchange(), true, false);
    }

    @Bean
    DirectExchange deadExchange(RabbitMqProperties properties) {
        return new DirectExchange(properties.deadExchange(), true, false);
    }

    @Bean
    Queue commandQueue(RabbitMqProperties properties) {
        return QueueBuilder.durable(properties.commandQueue())
                .deadLetterExchange(properties.deadExchange())
                .build();
    }

    @Bean
    Queue deadQueue(RabbitMqProperties properties) {
        return QueueBuilder.durable(properties.deadQueue()).build();
    }

    @Bean
    Binding commandBinding(Queue commandQueue, DirectExchange commandExchange, RabbitMqProperties properties) {
        return BindingBuilder.bind(commandQueue).to(commandExchange).with(properties.commandRoutingKey());
    }

    @Bean
    Binding deadBinding(Queue deadQueue, DirectExchange deadExchange, RabbitMqProperties properties) {
        return BindingBuilder.bind(deadQueue).to(deadExchange).with(properties.commandRoutingKey());
    }

    @Bean
    Jackson2JsonMessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    RabbitTemplate rabbitTemplate(
            ConnectionFactory connectionFactory,
            Jackson2JsonMessageConverter jackson2JsonMessageConverter
    ) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(jackson2JsonMessageConverter);
        return rabbitTemplate;
    }
}

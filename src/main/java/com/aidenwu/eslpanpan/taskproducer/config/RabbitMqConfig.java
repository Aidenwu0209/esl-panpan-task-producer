package com.aidenwu.eslpanpan.taskproducer.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.FanoutExchange;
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
    DirectExchange taskStatusExchange(RabbitMqProperties properties) {
        return new DirectExchange(properties.taskStatusExchange(), true, false);
    }

    @Bean
    FanoutExchange deadExchange(RabbitMqProperties properties) {
        return ExchangeBuilder.fanoutExchange(properties.deadExchange()).durable(true).build();
    }

    @Bean
    Queue commandQueue(RabbitMqProperties properties) {
        return QueueBuilder.durable(properties.commandQueue())
                .deadLetterExchange(properties.deadExchange())
                .build();
    }

    @Bean
    Queue taskStatusQueue(RabbitMqProperties properties) {
        return QueueBuilder.durable(properties.taskStatusQueue())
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
    Binding taskStatusBinding(Queue taskStatusQueue, DirectExchange taskStatusExchange, RabbitMqProperties properties) {
        return BindingBuilder.bind(taskStatusQueue).to(taskStatusExchange).with(properties.taskStatusRoutingKey());
    }

    @Bean
    Binding deadBinding(Queue deadQueue, FanoutExchange deadExchange) {
        return BindingBuilder.bind(deadQueue).to(deadExchange);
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

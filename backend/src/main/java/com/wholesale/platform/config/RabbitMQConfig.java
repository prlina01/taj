package com.wholesale.platform.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Exchanges
    public static final String FACTORY_EXCHANGE = "factory.exchange";

    // Queues
    public static final String FACTORY_HEARTBEAT_QUEUE = "factory.heartbeat";
    public static final String FACTORY_PRODUCTION_QUEUE = "factory.production";

    // Routing keys
    public static final String FACTORY_HEARTBEAT_KEY = "factory.heartbeat";
    public static final String FACTORY_PRODUCTION_KEY = "factory.production";

    @Bean
    public TopicExchange factoryExchange() {
        return new TopicExchange(FACTORY_EXCHANGE);
    }

    @Bean
    public Queue factoryHeartbeatQueue() {
        return QueueBuilder.durable(FACTORY_HEARTBEAT_QUEUE).build();
    }

    @Bean
    public Queue factoryProductionQueue() {
        return QueueBuilder.durable(FACTORY_PRODUCTION_QUEUE).build();
    }

    @Bean
    public Binding factoryHeartbeatBinding(
            @Qualifier("factoryHeartbeatQueue") Queue factoryHeartbeatQueue,
            TopicExchange factoryExchange) {
        return BindingBuilder.bind(factoryHeartbeatQueue).to(factoryExchange).with(FACTORY_HEARTBEAT_KEY);
    }

    @Bean
    public Binding factoryProductionBinding(
            @Qualifier("factoryProductionQueue") Queue factoryProductionQueue,
            TopicExchange factoryExchange) {
        return BindingBuilder.bind(factoryProductionQueue).to(factoryExchange).with(FACTORY_PRODUCTION_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter);
        return template;
    }
}

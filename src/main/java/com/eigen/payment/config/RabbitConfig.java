
package com.eigen.payment.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.retry.interceptor.RetryOperationsInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableRabbit
public class RabbitConfig {

    public static final String PAYMENT_QUEUE = "payment.queue";
    public static final String PAYMENT_EXCHANGE = "payment.exchange";
    public static final String PAYMENT_ROUTING_KEY = "payment.routing.key";

    public static final String SETTLEMENT_QUEUE = "settlement.queue";
    public static final String SETTLEMENT_EXCHANGE = "settlement.exchange";
    public static final String SETTLEMENT_ROUTING_KEY = "settlement.routing.key";
    public static final String SETTLEMENT_DLX = "settlement.dlx";
    public static final String SETTLEMENT_DLQ = "settlement.dlq";

    @Bean
    public Queue paymentQueue() {
        return QueueBuilder.durable(PAYMENT_QUEUE).build();
    }

    @Bean
    public TopicExchange paymentExchange() {
        return new TopicExchange(PAYMENT_EXCHANGE);
    }

    @Bean
    public Binding paymentBinding() {
        return BindingBuilder
                .bind(paymentQueue())
                .to(paymentExchange())
                .with(PAYMENT_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public Queue settlementQueue() {
        return QueueBuilder.durable(SETTLEMENT_QUEUE)
                .deadLetterExchange(SETTLEMENT_DLX).deadLetterRoutingKey(SETTLEMENT_DLQ).build();
    }

    @Bean
    public TopicExchange settlementExchange() {
        return new TopicExchange(SETTLEMENT_EXCHANGE);
    }

    @Bean
    public Binding settlementBinding() {
        return BindingBuilder
                .bind(settlementQueue())
                .to(settlementExchange())
                .with(SETTLEMENT_ROUTING_KEY);
    }

    @Bean
    public DirectExchange settlementDeadLetterExchange() {
        return new DirectExchange(SETTLEMENT_DLX);
    }

    @Bean
    public Queue settlementDeadLetterQueue() {
        return QueueBuilder.durable(SETTLEMENT_DLQ).build();
    }

    @Bean
    public Binding settlementDeadLetterBinding() {
        return BindingBuilder.bind(settlementDeadLetterQueue()).to(settlementDeadLetterExchange()).with(SETTLEMENT_DLQ);
    }

    @Bean
    public RetryOperationsInterceptor rabbitRetryInterceptor() {
        return RetryInterceptorBuilder.stateless().maxAttempts(4)
                .backOffOptions(1000, 2.0, 30000)
                .recoverer(new RejectAndDontRequeueRecoverer()).build();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, Jackson2JsonMessageConverter messageConverter,
            RetryOperationsInterceptor rabbitRetryInterceptor) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setAdviceChain(rabbitRetryInterceptor);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter());
        return template;
    }
}

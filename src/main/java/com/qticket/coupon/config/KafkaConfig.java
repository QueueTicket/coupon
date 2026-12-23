package com.qticket.coupon.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.springframework.boot.autoconfigure.kafka.DefaultKafkaProducerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import java.util.Map;

@Configuration
public class KafkaConfig {

    private static final int SEND_TIMEOUT_MS = 3000;

    @Bean
    public NewTopic adminIssueCouponTopic() {
        return TopicBuilder.name("admin-coupon-topic")
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic customerIssueCouponTopic() {
        return TopicBuilder.name("customer-coupon-topic")
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public DefaultKafkaProducerFactoryCustomizer producerTimeout() {
        // 쿠폰 발급 API가 발송 결과를 기다리므로 기본 제한 시간(연결 60초, 발송 120초)을 줄인다
        return producerFactory -> producerFactory.updateConfigs(Map.of(
                ProducerConfig.MAX_BLOCK_MS_CONFIG, SEND_TIMEOUT_MS,
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, SEND_TIMEOUT_MS,
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, SEND_TIMEOUT_MS
        ));
    }

    @Bean
    public DefaultErrorHandler errorHandler() {
        // 3번 재시도, 재시도 간격 1초
        return new DefaultErrorHandler(new FixedBackOff(1000L, 3));
    }
}

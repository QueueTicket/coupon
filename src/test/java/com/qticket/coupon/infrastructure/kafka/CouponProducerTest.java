package com.qticket.coupon.infrastructure.kafka;

import com.qticket.coupon.application.coupon.dto.request.IssueByCustomerRequestDto;
import com.qticket.coupon.application.message.Producer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.Message;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig
class CouponProducerTest {

    @Configuration
    @EnableRetry
    @Import(CouponProducer.class)
    static class TestConfig {
    }

    @MockBean
    private KafkaTemplate<String, Object> kafkaTemplate;
    @Autowired
    private Producer producer;

    @Test
    void 발송에_실패하면_간격을_1초_2초로_늘려_다시_보낸다() {
        // given
        List<Long> sentAt = new ArrayList<>();
        when(kafkaTemplate.send(any(Message.class))).thenAnswer(invocation -> {
            sentAt.add(System.nanoTime());
            return sentAt.size() < 3
                    ? CompletableFuture.failedFuture(new KafkaException("발송 실패"))
                    : CompletableFuture.completedFuture(null);
        });

        // when
        producer.sendIssueByCustomerMessage(1L, "CUSTOMER", new IssueByCustomerRequestDto());

        // then
        assertThat(sentAt).hasSize(3);
        assertThat(Duration.ofNanos(sentAt.get(1) - sentAt.get(0))).isGreaterThan(Duration.ofMillis(900));
        assertThat(Duration.ofNanos(sentAt.get(2) - sentAt.get(1))).isGreaterThan(Duration.ofMillis(1900));
    }

    @Test
    void 세_번_모두_실패하면_예외를_던진다() {
        // given
        when(kafkaTemplate.send(any(Message.class)))
                .thenReturn(CompletableFuture.failedFuture(new KafkaException("발송 실패")));

        // when & then
        assertThatThrownBy(() -> producer.sendIssueByCustomerMessage(1L, "CUSTOMER", new IssueByCustomerRequestDto()))
                .hasCauseInstanceOf(KafkaException.class);
        verify(kafkaTemplate, times(3)).send(any(Message.class));
    }
}

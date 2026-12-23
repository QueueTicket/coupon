package com.qticket.coupon.application.coupon.service;

import com.qticket.coupon.application.cache.CacheRepository;
import com.qticket.coupon.application.coupon.dto.request.IssueByCustomerRequestDto;
import com.qticket.coupon.application.message.Producer;
import com.qticket.coupon.domain.coupon.enums.CouponTarget;
import com.qticket.coupon.domain.coupon.enums.DiscountPolicy;
import com.qticket.coupon.domain.coupon.model.Coupon;
import com.qticket.coupon.domain.coupon.repository.CouponRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.KafkaException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CouponSendFailureTest {

    @Mock
    private CouponRepository couponRepository;
    @Mock
    private Producer producer;
    @Mock
    private CacheRepository cacheRepository;
    @InjectMocks
    private CouponServiceImpl couponService;

    @Test
    void 발송에_실패하면_수량과_발급_기록을_되돌린다() {
        // given
        Long userId = 1L;
        UUID couponId = UUID.randomUUID();
        IssueByCustomerRequestDto request = new IssueByCustomerRequestDto();
        request.setCouponId(couponId);
        when(couponRepository.findById(couponId)).thenReturn(Optional.of(createCoupon()));
        when(cacheRepository.decreaseCouponQuantity(couponId)).thenReturn(99L);
        doThrow(new CompletionException(new KafkaException("발송 실패")))
                .when(producer).sendIssueByCustomerMessage(any(), any(), any());

        // when & then
        assertThatThrownBy(() -> couponService.sendIssueByCustomer(userId, "CUSTOMER", request))
                .isInstanceOf(CompletionException.class);
        verify(cacheRepository).increaseCouponQuantity(couponId);
        verify(cacheRepository).cancelIssue(userId);
    }

    private Coupon createCoupon() {
        LocalDateTime now = LocalDateTime.now();
        return Coupon.create("테스트 쿠폰", 20000, DiscountPolicy.FIXED, 0, CouponTarget.ALL,
                now.minusDays(1), now.plusDays(1), 10000, 100, 5);
    }
}

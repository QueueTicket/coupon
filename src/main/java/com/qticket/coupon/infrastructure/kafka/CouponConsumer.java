package com.qticket.coupon.infrastructure.kafka;

import com.qticket.coupon.application.cache.CacheRepository;
import com.qticket.coupon.application.coupon.dto.request.IssueByAdminRequestDto;
import com.qticket.coupon.application.coupon.dto.request.IssueByCustomerRequestDto;
import com.qticket.coupon.application.coupon.exception.AlreadyIssuedUserException;
import com.qticket.coupon.application.coupon.service.CouponService;
import com.qticket.coupon.application.message.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CouponConsumer implements Consumer {

    private final CouponService couponService;
    private final CacheRepository cacheRepository;

    @Override
    @KafkaListener(topics = "admin-coupon-topic", groupId = "coupon-group")
    public void listenIssueByAdminMessage(@Header("X-USER-ID") String userId, @Header("X-USER-ROLE") String userRole, IssueByAdminRequestDto issueByAdminRequestDto) {

        couponService.issueByAdmin(issueByAdminRequestDto);

    }

    @Override
    @KafkaListener(topics = "customer-coupon-topic", groupId = "coupon-group")
    public void listenIssueByCustomerMessage(@Header("X-USER-ID") String userId, @Header("X-USER-ROLE") String userRole, IssueByCustomerRequestDto issueByCustomerRequestDto) {

        try {
            couponService.issueByCustomer(Long.parseLong(userId), issueByCustomerRequestDto);
        } catch (AlreadyIssuedUserException e) {
            if (cacheRepository.getCouponQuantityById(issueByCustomerRequestDto.getCouponId()) != null) {
                cacheRepository.increaseCouponQuantity(issueByCustomerRequestDto.getCouponId());
            }
        }
    }

    @Override
    @KafkaListener(topics = "payment-cancel-topic", groupId = "coupon-group")
    public void listenPaymentCancelMessage(@Header("X-USER-ID") String userId, @Header("X-USER-ROLE") String userRole, String couponIdStr) {
        // 사가 패턴(Saga Pattern): 결제 취소 시 비동기로 쿠폰 재고를 원복하는 보상 트랜잭션
        try {
            java.util.UUID couponId = java.util.UUID.fromString(couponIdStr);
            cacheRepository.increaseCouponQuantity(couponId);
            // 필요하다면 couponService 를 통해 RDBMS의 Coupon 상태도 함께 업데이트할 수 있습니다.
        } catch (Exception e) {
            // 에러 발생 시 DLQ(Dead Letter Queue)로 보내거나 재시도 로직을 태웁니다.
            throw e;
        }
    }
}

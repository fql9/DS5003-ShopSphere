package com.shop.event;

import com.shop.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Sends notifications only after the originating transaction has committed. */
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final EmailService emailService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUserRegistered(UserRegisteredEvent e) {
        emailService.sendWelcomeMail(e.name(), e.email());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderPlaced(OrderPlacedEvent e) {
        emailService.sendOrderPlacedMail(e.customerName(), e.customerEmail(), e.orderId(), e.totalAmount(), e.currency());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderStatusChanged(OrderStatusChangedEvent e) {
        emailService.sendOrderStatusMail(e.customerName(), e.customerEmail(), e.orderId(), e.newStatus());
    }
}

package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.NotificationDelivery;

public interface EmailSender {
    void send(NotificationDelivery delivery);
}

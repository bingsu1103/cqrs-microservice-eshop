package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.NotificationDelivery;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
public class SmtpEmailSender implements EmailSender {
    private final JavaMailSender mailSender;
    private final String from;

    public SmtpEmailSender(JavaMailSender mailSender,
                           @Value("${eshop.notification.from:no-reply@eshop.local}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(NotificationDelivery delivery) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            message.setHeader("Message-ID", "<" + delivery.getEventId() + "@eshop.local>");
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(delivery.getRecipientEmail());
            helper.setSubject(delivery.getSubject());
            helper.setText(delivery.getTextBody(), delivery.getHtmlBody());
            mailSender.send(message);
        } catch (Exception exception) {
            throw new NotificationDeliveryException("SMTP delivery failed", exception);
        }
    }
}

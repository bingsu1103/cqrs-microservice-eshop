package com.ngogia.eshop.notification.service;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SmtpEmailSenderTest {
    @Test
    void buildsMultipartEmailWithDeterministicMessageId() throws Exception {
        JavaMailSender mail = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mail.createMimeMessage()).thenReturn(message);
        SmtpEmailSender sender = new SmtpEmailSender(mail, "no-reply@eshop.local");
        var delivery = com.ngogia.eshop.notification.domain.NotificationDeliveryTest.delivery();

        sender.send(delivery);

        verify(mail).send(message);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("u@example.com");
        assertThat(message.getSubject()).isEqualTo("subject");
        assertThat(message.getHeader("Message-ID", null)).contains(delivery.getEventId().toString());
    }

    @Test
    void wrapsMailFailureWithoutLeakingBody() {
        JavaMailSender mail = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mail.createMimeMessage()).thenReturn(message);
        doThrow(new IllegalStateException("smtp unavailable")).when(mail).send(message);
        SmtpEmailSender sender = new SmtpEmailSender(mail, "no-reply@eshop.local");

        assertThatThrownBy(() -> sender.send(
                com.ngogia.eshop.notification.domain.NotificationDeliveryTest.delivery()))
                .isInstanceOf(NotificationDeliveryException.class)
                .hasMessage("SMTP delivery failed");
    }
}

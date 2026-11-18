package com.ngogia.eshop.notification.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMailConfigurationTest {

    @Test
    void boundsSmtpConnectionReadAndWriteWaits() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Properties properties = yaml.getObject();

        assertThat(properties).isNotNull();
        assertThat(properties.getProperty("spring.mail.properties.mail.smtp.connectiontimeout"))
                .isEqualTo("${SMTP_CONNECTION_TIMEOUT:5000}");
        assertThat(properties.getProperty("spring.mail.properties.mail.smtp.timeout"))
                .isEqualTo("${SMTP_READ_TIMEOUT:10000}");
        assertThat(properties.getProperty("spring.mail.properties.mail.smtp.writetimeout"))
                .isEqualTo("${SMTP_WRITE_TIMEOUT:10000}");
    }
}

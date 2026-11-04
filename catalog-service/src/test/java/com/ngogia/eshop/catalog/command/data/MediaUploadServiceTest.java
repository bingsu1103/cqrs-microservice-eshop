package com.ngogia.eshop.catalog.command.data;

import com.ngogia.eshop.catalog.command.model.CreateMediaUploadRequest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MediaUploadServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-04T10:00:00Z");

    @ParameterizedTest
    @CsvSource({"image/jpeg,.jpg", "image/png,.png", "image/webp,.webp"})
    void createsRestrictedTenMinutePresignedUpload(String contentType, String extension) {
        try (S3Presigner presigner = presigner()) {
            var result = new MediaUploadService(
                    presigner, Clock.fixed(NOW, ZoneOffset.UTC), "catalog-media"
            ).createUpload(UUID.fromString("f740a564-07fb-4ac9-b85c-72c4f611af6a"),
                    new CreateMediaUploadRequest(contentType, 1024));

            assertThat(result.objectKey())
                    .startsWith("catalog/products/f740a564-07fb-4ac9-b85c-72c4f611af6a/")
                    .endsWith(extension);
            assertThat(result.uploadUrl()).startsWith("http://localhost:9000/catalog-media/")
                    .contains("X-Amz-Expires=600");
            assertThat(result.requiredHeaders())
                    .containsEntry("Content-Type", contentType)
                    .containsEntry("Content-Length", "1024");
            assertThat(result.expiresAt()).isEqualTo(NOW.plusSeconds(600));
        }
    }

    @Test
    void rejectsNonImageMedia() {
        try (S3Presigner presigner = presigner()) {
            MediaUploadService service = new MediaUploadService(
                    presigner, Clock.systemUTC(), "catalog-media"
            );
            assertThatThrownBy(() -> service.createUpload(
                    UUID.randomUUID(), new CreateMediaUploadRequest("text/html", 100)
            )).hasMessage("Media type must be image/jpeg, image/png or image/webp");
        }
    }

    private S3Presigner presigner() {
        return S3Presigner.builder()
                .region(Region.US_EAST_1)
                .endpointOverride(URI.create("http://localhost:9000"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("test-access", "test-secret")
                ))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }
}

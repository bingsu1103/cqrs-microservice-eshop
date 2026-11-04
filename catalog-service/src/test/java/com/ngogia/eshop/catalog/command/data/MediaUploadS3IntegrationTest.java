package com.ngogia.eshop.catalog.command.data;

import com.ngogia.eshop.catalog.command.model.CreateMediaUploadRequest;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.containers.wait.strategy.Wait;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class MediaUploadS3IntegrationTest {
    private static final String ACCESS_KEY = "catalog-test-access";
    private static final String SECRET_KEY = "catalog-test-secret-123";
    private static final String BUCKET = "catalog-media-test";

    @Container
    static final GenericContainer<?> S3 = new GenericContainer<>(DockerImageName.parse(
            "localstack/localstack:4.9.2"
    )).withExposedPorts(4566)
            .withEnv("SERVICES", "s3")
            .waitingFor(Wait.forHttp("/_localstack/health").forPort(4566));

    @Test
    void uploadsThroughPresignedUrlAndStoresObject() throws Exception {
        URI endpoint = URI.create("http://" + S3.getHost() + ":" + S3.getMappedPort(4566));
        StaticCredentialsProvider credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(ACCESS_KEY, SECRET_KEY)
        );
        S3Configuration s3Configuration = S3Configuration.builder().pathStyleAccessEnabled(true).build();
        try (S3Client client = S3Client.builder()
                .region(Region.US_EAST_1)
                .endpointOverride(endpoint)
                .credentialsProvider(credentials)
                .serviceConfiguration(s3Configuration)
                .build();
             S3Presigner presigner = S3Presigner.builder()
                     .region(Region.US_EAST_1)
                     .endpointOverride(endpoint)
                     .credentialsProvider(credentials)
                     .serviceConfiguration(s3Configuration)
                     .build()) {
            client.createBucket(CreateBucketRequest.builder().bucket(BUCKET).build());
            byte[] body = "fake-image-content".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            MediaUploadService service = new MediaUploadService(
                    presigner,
                    Clock.fixed(Instant.parse("2026-11-04T10:00:00Z"), ZoneOffset.UTC),
                    BUCKET
            );
            var upload = service.createUpload(
                    UUID.randomUUID(), new CreateMediaUploadRequest("image/webp", body.length)
            );

            HttpResponse<Void> response = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create(upload.uploadUrl()))
                            .header("Content-Type", "image/webp")
                            .PUT(HttpRequest.BodyPublishers.ofByteArray(body))
                            .build(),
                    HttpResponse.BodyHandlers.discarding()
            );

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(client.headObject(HeadObjectRequest.builder()
                    .bucket(BUCKET).key(upload.objectKey()).build()).contentLength()).isEqualTo(body.length);
        }
    }
}

package com.ngogia.eshop.catalog.command.data;

import com.ngogia.eshop.catalog.command.model.CreateMediaUploadRequest;
import com.ngogia.eshop.catalog.command.model.MediaUploadResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class MediaUploadService {
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final Duration EXPIRY = Duration.ofMinutes(10);

    private final S3Presigner presigner;
    private final Clock clock;
    private final String bucket;

    public MediaUploadService(
            S3Presigner presigner,
            Clock clock,
            @Value("${eshop.media.bucket}") String bucket
    ) {
        this.presigner = presigner;
        this.clock = clock;
        this.bucket = bucket;
    }

    public MediaUploadResponse createUpload(UUID productId, CreateMediaUploadRequest request) {
        if (!ALLOWED_TYPES.contains(request.contentType())) {
            throw new IllegalArgumentException("Media type must be image/jpeg, image/png or image/webp");
        }
        String objectKey = "catalog/products/" + productId + "/" + UUID.randomUUID()
                + extension(request.contentType());
        PutObjectRequest putObject = PutObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                .contentType(request.contentType())
                .contentLength(request.contentLength())
                .build();
        var signed = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(EXPIRY)
                .putObjectRequest(putObject)
                .build());
        Instant expiresAt = Instant.now(clock).plus(EXPIRY);
        return new MediaUploadResponse(
                objectKey,
                signed.url().toString(),
                Map.of("Content-Type", request.contentType(), "Content-Length", Long.toString(request.contentLength())),
                expiresAt
        );
    }

    private static String extension(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> throw new IllegalArgumentException("Unsupported media type");
        };
    }
}

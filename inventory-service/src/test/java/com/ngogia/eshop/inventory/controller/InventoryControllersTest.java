package com.ngogia.eshop.inventory.controller;

import com.ngogia.eshop.inventory.domain.InventoryRuleViolation;
import com.ngogia.eshop.inventory.domain.ReservationStatus;
import com.ngogia.eshop.inventory.dto.AdjustStockRequest;
import com.ngogia.eshop.inventory.dto.InventoryResponse;
import com.ngogia.eshop.inventory.dto.ReleaseReservationRequest;
import com.ngogia.eshop.inventory.dto.ReservationResponse;
import com.ngogia.eshop.inventory.dto.ReserveStockRequest;
import com.ngogia.eshop.inventory.dto.StockAdjustmentResponse;
import com.ngogia.eshop.inventory.service.InventoryNotFound;
import com.ngogia.eshop.inventory.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.Map;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InventoryControllersTest {

    private static final UUID SKU_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID ORDER_ID = UUID.fromString("00000000-0000-0000-0000-000000000201");
    private static final UUID CORRELATION_ID = UUID.fromString("00000000-0000-0000-0000-000000000301");
    private static final Instant NOW = Instant.parse("2026-11-04T12:00:00Z");

    @Test
    void queryControllerReturnsShortPublicCacheResponse() {
        InventoryService service = mock(InventoryService.class);
        var inventory = new InventoryResponse(SKU_ID, 10, 2, 8, 1, NOW);
        when(service.availability(SKU_ID)).thenReturn(inventory);
        var response = new InventoryQueryController(service).availability(SKU_ID);
        assertThat(response.getBody()).isEqualTo(inventory);
        assertThat(response.getHeaders().getCacheControl()).contains("max-age=5").contains("public");
    }

    @Test
    void adminControllerMapsRequestAndJwtMetadata() {
        InventoryService service = mock(InventoryService.class);
        var request = new AdjustStockRequest(SKU_ID, 5L, "restock");
        var expected = new StockAdjustmentResponse(
                UUID.randomUUID(), SKU_ID, 5, 5, 0, 5, CORRELATION_ID, NOW);
        when(service.adjust(SKU_ID, 5, "restock", "key-1",
                new com.ngogia.eshop.inventory.service.RequestMetadata("subject-1", CORRELATION_ID)))
                .thenReturn(expected);

        var actual = new InventoryAdminController(service).adjust(
                request, "key-1", CORRELATION_ID.toString(), jwtAuthentication());
        assertThat(actual).isEqualTo(expected);
        new InventoryAdminController(service).ledger(SKU_ID, 25);
        verify(service).ledger(SKU_ID, 25);

        var controller = new InventoryAdminController(service);
        controller.inventory(SKU_ID, true, 5, 1, 10);
        controller.inventoryBatch(List.of(SKU_ID));
        controller.reservations(ReservationStatus.ACTIVE, ORDER_ID, SKU_ID, NOW, 0, 25);
        controller.releaseReservation(ORDER_ID, SKU_ID, new ReleaseReservationRequest("manual recovery"),
                CORRELATION_ID.toString(), jwtAuthentication());
        verify(service).listInventory(SKU_ID, true, 5, 1, 10);
        verify(service).inventoryBatch(List.of(SKU_ID));
        verify(service).listReservations(ReservationStatus.ACTIVE, ORDER_ID, SKU_ID, NOW, 0, 25);
        verify(service).release(org.mockito.ArgumentMatchers.eq(ORDER_ID),
                org.mockito.ArgumentMatchers.eq(SKU_ID), org.mockito.ArgumentMatchers.eq("manual recovery"),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void reservationControllerMapsAllLifecycleOperations() {
        InventoryService service = mock(InventoryService.class);
        var controller = new InventoryReservationController(service);
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "order-service", "ignored", java.util.List.of());
        var request = new ReserveStockRequest(ORDER_ID, SKU_ID, 2);

        controller.reserve(request, null, authentication);
        controller.release(ORDER_ID, SKU_ID, null, "", authentication);
        controller.release(ORDER_ID, SKU_ID, new ReleaseReservationRequest("cancelled"),
                CORRELATION_ID.toString(), authentication);
        controller.confirm(ORDER_ID, SKU_ID, CORRELATION_ID.toString(), authentication);
        controller.get(ORDER_ID, SKU_ID);

        verify(service).reserve(org.mockito.ArgumentMatchers.eq(ORDER_ID),
                org.mockito.ArgumentMatchers.eq(SKU_ID), org.mockito.ArgumentMatchers.eq(2L),
                org.mockito.ArgumentMatchers.any());
        verify(service).release(org.mockito.ArgumentMatchers.eq(ORDER_ID),
                org.mockito.ArgumentMatchers.eq(SKU_ID), org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.any());
        verify(service).release(org.mockito.ArgumentMatchers.eq(ORDER_ID),
                org.mockito.ArgumentMatchers.eq(SKU_ID), org.mockito.ArgumentMatchers.eq("cancelled"),
                org.mockito.ArgumentMatchers.any());
        verify(service).confirm(org.mockito.ArgumentMatchers.eq(ORDER_ID),
                org.mockito.ArgumentMatchers.eq(SKU_ID), org.mockito.ArgumentMatchers.any());
        verify(service).getReservation(ORDER_ID, SKU_ID);
    }

    @Test
    void exceptionHandlerProducesProblemDetails() {
        InventoryExceptionHandler handler = new InventoryExceptionHandler();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/inventory/test");
        request.addHeader("X-Correlation-ID", CORRELATION_ID.toString());

        var notFound = handler.notFound(new InventoryNotFound(SKU_ID), request);
        var conflict = handler.conflict(new InventoryRuleViolation("invalid stock"), request);
        var badRequest = handler.badRequest(new IllegalArgumentException("invalid UUID"), request);

        assertThat(notFound.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(notFound.getProperties()).containsEntry("correlationId", CORRELATION_ID.toString());
        assertThat(conflict.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(badRequest.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void metadataFactoryUsesJwtSubjectOrAuthenticationNameAndValidatesRecord() {
        var jwtMetadata = RequestMetadataFactory.from(jwtAuthentication(), CORRELATION_ID.toString());
        assertThat(jwtMetadata.actorId()).isEqualTo("subject-1");
        assertThat(jwtMetadata.correlationId()).isEqualTo(CORRELATION_ID);

        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "order-service", "ignored", java.util.List.of());
        var generated = RequestMetadataFactory.from(authentication, null);
        assertThat(generated.actorId()).isEqualTo("order-service");
        assertThat(generated.correlationId()).isNotNull();
    }

    private JwtAuthenticationToken jwtAuthentication() {
        Jwt jwt = new Jwt("token", NOW, NOW.plusSeconds(60), Map.of("alg", "none"),
                Map.of("sub", "subject-1"));
        return new JwtAuthenticationToken(jwt);
    }
}

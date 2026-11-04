package com.ngogia.eshop.catalog.command.controller;

import com.ngogia.eshop.catalog.command.command.ChangeProductStatusCommand;
import com.ngogia.eshop.catalog.command.command.CreateProductCommand;
import com.ngogia.eshop.catalog.command.command.UpdateProductCommand;
import com.ngogia.eshop.catalog.command.model.ChangeProductStatusRequest;
import com.ngogia.eshop.catalog.command.model.CreateProductRequest;
import com.ngogia.eshop.catalog.command.model.UpdateProductRequest;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProductCommandControllerTest {

    private static final Instant NOW = Instant.parse("2026-11-04T00:00:00Z");

    @Mock
    private CommandGateway commandGateway;

    private ProductCommandController controller;

    @BeforeEach
    void setUp() {
        controller = new ProductCommandController(commandGateway, Clock.fixed(NOW, ZoneOffset.UTC));
        MockHttpServletRequest servletRequest = new MockHttpServletRequest();
        servletRequest.setScheme("https");
        servletRequest.setServerName("shop.example.com");
        servletRequest.setServerPort(443);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(servletRequest));
    }

    @Test
    void dispatchesCreateCommandAndReturnsLocation() {
        CreateProductRequest request = new CreateProductRequest(
                "Keyboard", "keyboard", "", UUID.randomUUID(), UUID.randomUUID(), Map.of(),
                List.of(new CreateProductRequest.CreateSkuRequest("KB-1", Map.of(), 1000))
        );

        var response = controller.create(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation().toString())
                .contains("/api/v1/catalog/products/");
        ArgumentCaptor<CreateProductCommand> captor = ArgumentCaptor.forClass(CreateProductCommand.class);
        verify(commandGateway).sendAndWait(captor.capture());
        assertThat(captor.getValue().occurredAt()).isEqualTo(NOW);
    }

    @Test
    void dispatchesUpdateAndStatusCommands() {
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        UpdateProductRequest update = new UpdateProductRequest(
                "Keyboard Pro", "Updated", UUID.randomUUID(), UUID.randomUUID(), Map.of(),
                List.of(new UpdateProductRequest.UpdateSkuRequest(skuId, "KB-1", Map.of(), 2000))
        );

        assertThat(controller.update(productId, update).productId()).isEqualTo(productId);
        assertThat(controller.changeStatus(
                productId, new ChangeProductStatusRequest(ProductStatus.ACTIVE)
        ).productId()).isEqualTo(productId);

        verify(commandGateway).sendAndWait(org.mockito.ArgumentMatchers.any(UpdateProductCommand.class));
        verify(commandGateway).sendAndWait(org.mockito.ArgumentMatchers.any(ChangeProductStatusCommand.class));
    }
}

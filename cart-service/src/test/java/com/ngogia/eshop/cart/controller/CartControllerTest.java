package com.ngogia.eshop.cart.controller;

import com.ngogia.eshop.cart.dto.AddCartItemRequest;
import com.ngogia.eshop.cart.dto.CartResponse;
import com.ngogia.eshop.cart.dto.CartValidationResponse;
import com.ngogia.eshop.cart.dto.UpdateCartItemRequest;
import com.ngogia.eshop.cart.service.CartService;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CartControllerTest {
    private final CartService service = mock(CartService.class);
    private final CartController controller = new CartController(service);
    private final Jwt jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(60),
            Map.of("alg", "none"), Map.of("sub", "owner-from-jwt"));
    private final UUID productId = UUID.randomUUID();
    private final UUID skuId = UUID.randomUUID();

    @Test
    void allOperationsUseJwtSubjectAsOwner() {
        CartResponse response = new CartResponse(List.of(), 0, 0, 0, "VND", 0,
                Instant.now(), Instant.now().plusSeconds(60));
        CartValidationResponse validation = new CartValidationResponse(false, response, List.of(), Instant.now());
        when(service.get("owner-from-jwt")).thenReturn(response);
        when(service.add("owner-from-jwt", productId, skuId, 2)).thenReturn(response);
        when(service.updateQuantity("owner-from-jwt", skuId, 3)).thenReturn(response);
        when(service.remove("owner-from-jwt", skuId)).thenReturn(response);
        when(service.validateForCheckout("owner-from-jwt")).thenReturn(validation);

        assertThat(controller.get(jwt)).isSameAs(response);
        assertThat(controller.add(jwt, new AddCartItemRequest(productId, skuId, 2))).isSameAs(response);
        assertThat(controller.update(jwt, skuId, new UpdateCartItemRequest(3))).isSameAs(response);
        assertThat(controller.remove(jwt, skuId)).isSameAs(response);
        assertThat(controller.validate(jwt)).isSameAs(validation);
        assertThat(controller.clear(jwt).getStatusCode().value()).isEqualTo(204);

        verify(service).clear("owner-from-jwt");
    }
}

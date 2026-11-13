package com.ngogia.eshop.order.saga;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Field;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OrderSagaSerializationTest {
    @Test
    void preservesWorkflowStateWhenSagaIsPersistedAndRestored() throws Exception {
        UUID orderId = UUID.randomUUID();
        OrderSaga saga = new OrderSaga();
        field(saga, "orderId", orderId);
        field(saga, "amount", 130_000L);
        field(saga, "currency", "VND");
        field(saga, "stockReserved", true);

        ObjectMapper mapper = new ObjectMapper();
        OrderSaga restored = mapper.readValue(mapper.writeValueAsBytes(saga), OrderSaga.class);

        assertThat(field(restored, "orderId")).isEqualTo(orderId);
        assertThat(field(restored, "amount")).isEqualTo(130_000L);
        assertThat(field(restored, "currency")).isEqualTo("VND");
        assertThat(field(restored, "stockReserved")).isEqualTo(true);
    }

    private static Object field(OrderSaga saga, String name) throws Exception {
        Field field = OrderSaga.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(saga);
    }

    private static void field(OrderSaga saga, String name, Object value) throws Exception {
        Field field = OrderSaga.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(saga, value);
    }
}

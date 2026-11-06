package com.ngogia.eshop.order.command.data;

import com.ngogia.eshop.order.command.command.PlaceOrderCommand;
import org.axonframework.commandhandling.CommandMessage;
import org.axonframework.messaging.InterceptorChain;
import org.axonframework.messaging.MessageHandlerInterceptor;
import org.axonframework.messaging.unitofwork.UnitOfWork;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
public class OrderIdempotencyInterceptor implements MessageHandlerInterceptor<CommandMessage<?>> {
    private final OrderIdempotencyKeyRepository repository;

    public OrderIdempotencyInterceptor(OrderIdempotencyKeyRepository repository) {
        this.repository = repository;
    }

    @Override
    public Object handle(UnitOfWork<? extends CommandMessage<?>> unitOfWork,
                         InterceptorChain chain) throws Exception {
        if (unitOfWork.getMessage().getPayload() instanceof PlaceOrderCommand command) {
            var existing = repository.findByCustomerIdAndIdempotencyKey(
                    command.customerId(), command.idempotencyKey()).orElse(null);
            if (existing != null && !existing.orderId().equals(command.orderId())) {
                throw new DuplicateCheckout(existing.orderId());
            }
            if (existing == null) {
                try {
                    repository.saveAndFlush(new OrderIdempotencyKey(
                            command.customerId(), command.idempotencyKey(), command.orderId(), command.occurredAt()));
                } catch (DataIntegrityViolationException exception) {
                    UUIDResolver.throwDuplicate(repository, command);
                }
            }
        }
        return chain.proceed();
    }

    private static final class UUIDResolver {
        private static void throwDuplicate(OrderIdempotencyKeyRepository repository, PlaceOrderCommand command) {
            var existing = repository.findByCustomerIdAndIdempotencyKey(
                    command.customerId(), command.idempotencyKey()).orElseThrow();
            throw new DuplicateCheckout(existing.orderId());
        }
    }
}

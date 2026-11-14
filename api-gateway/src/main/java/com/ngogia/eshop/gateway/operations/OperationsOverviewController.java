package com.ngogia.eshop.gateway.operations;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1/admin/operations")
public class OperationsOverviewController {
    private final OperationsOverviewService service;

    public OperationsOverviewController(OperationsOverviewService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    public Mono<OperationsOverviewService.OverviewResponse> overview() {
        return service.overview();
    }
}

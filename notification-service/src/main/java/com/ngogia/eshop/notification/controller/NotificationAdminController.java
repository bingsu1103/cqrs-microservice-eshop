package com.ngogia.eshop.notification.controller;

import com.ngogia.eshop.notification.domain.DeliveryStatus;
import com.ngogia.eshop.notification.service.NotificationAdminResponse;
import com.ngogia.eshop.notification.service.NotificationAdminService;
import com.ngogia.eshop.notification.service.NotificationPageResponse;
import com.ngogia.eshop.notification.service.NotificationStatsResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/notifications")
public class NotificationAdminController {
    private final NotificationAdminService service;

    public NotificationAdminController(NotificationAdminService service) {
        this.service = service;
    }

    @GetMapping
    public NotificationPageResponse list(@RequestParam(required = false) DeliveryStatus status,
                                         @RequestParam(name = "q", required = false) String search,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return service.list(status, search, page, size);
    }

    @GetMapping("/stats")
    public NotificationStatsResponse stats() { return service.stats(); }

    @GetMapping("/{deliveryId}")
    public NotificationAdminResponse get(@PathVariable UUID deliveryId) { return service.get(deliveryId); }

    @PostMapping("/{deliveryId}/retry")
    public NotificationAdminResponse retry(@PathVariable UUID deliveryId) { return service.retry(deliveryId); }
}

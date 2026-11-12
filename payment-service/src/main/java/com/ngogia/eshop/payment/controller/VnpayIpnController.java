package com.ngogia.eshop.payment.controller;

import com.ngogia.eshop.payment.service.VnpayIpnResult;
import com.ngogia.eshop.payment.service.VnpayIpnService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments/vnpay")
public class VnpayIpnController {
    private final VnpayIpnService service;

    public VnpayIpnController(VnpayIpnService service) {
        this.service = service;
    }

    @GetMapping("/ipn")
    public VnpayIpnResult ipn(@RequestParam Map<String, String> parameters) {
        return service.process(parameters);
    }
}

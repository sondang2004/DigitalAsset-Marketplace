package com.digitalasset.api_gateway.config;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TestController {

    @GetMapping("/actuator/health")
    public String health() {
        return "OK";
    }

    @GetMapping("/secure")
    public String secure() {
        return "SECURE";
    }

    @GetMapping("/internal/test")
    public String internal() {
        return "INTERNAL";
    }
}
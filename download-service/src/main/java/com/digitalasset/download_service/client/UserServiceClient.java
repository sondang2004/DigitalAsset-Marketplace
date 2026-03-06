package com.digitalasset.download_service.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import java.util.UUID;

@FeignClient(name = "user-service", url = "${services.user.url}")
public interface UserServiceClient {

    @PutMapping("/{userId}/suspend")
    void suspendUser(@PathVariable("userId") UUID userId);
}

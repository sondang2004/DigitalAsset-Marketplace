package com.digitalasset.user_service.internal.controller;

import com.digitalasset.user_service.internal.dto.UserContextRequest;
import com.digitalasset.user_service.internal.dto.UserContextResponse;
import com.digitalasset.user_service.internal.service.DecisionEngineService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal")
public class InternalController {

    private final DecisionEngineService decisionEngine;

    @PostMapping("/user-context")
    public ResponseEntity<UserContextResponse> evaluateContext(@RequestBody UserContextRequest request) {
        return ResponseEntity.ok(decisionEngine.evaluateAccess(request));
    }
}

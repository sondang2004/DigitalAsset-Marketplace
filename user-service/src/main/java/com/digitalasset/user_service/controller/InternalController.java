package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.request.UserContextRequest;
import com.digitalasset.user_service.dto.response.UserContextResponse;
import com.digitalasset.user_service.service.DecisionEngineService;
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
        UserContextResponse response = decisionEngine.evaluateAccess(request);
        return ResponseEntity.ok(response);
    }
}

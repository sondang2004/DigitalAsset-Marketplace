package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.IdempotencyKey;
import com.digitalasset.payment_service.repository.IdempotencyKeyRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class IdempotencyService {

    private final IdempotencyKeyRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public Optional<IdempotencyKey> getRecord(String key) {
        return repository.findByIdempotencyKey(key);
    }

    @Transactional
    public void saveRecord(String key, String requestHash, Object response, int code) {
        try {
            String responseBody = objectMapper.writeValueAsString(response);
            IdempotencyKey record = IdempotencyKey.builder()
                    .idempotencyKey(key)
                    .requestHash(requestHash)
                    .responseBody(responseBody)
                    .responseCode(code)
                    .build();
            repository.save(record);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize idempotency response", e);
        }
    }

    public String calculateHash(Object payload) {
        if (payload == null) return "EMPTY";
        try {
            // Simple hash for demo purposes, in production use SHA-256
            return String.valueOf(objectMapper.writeValueAsString(payload).hashCode());
        } catch (JsonProcessingException e) {
            return "HASH_ERROR";
        }
    }
}

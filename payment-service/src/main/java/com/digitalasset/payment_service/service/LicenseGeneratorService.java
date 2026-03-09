package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.LicenseKey;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.LicenseStatus;
import com.digitalasset.payment_service.repository.LicenseKeyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LicenseGeneratorService {

    private final LicenseKeyRepository licenseKeyRepository;
    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int KEY_LENGTH = 25;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    public List<LicenseKey> generateLicensesForOrder(List<OrderItem> items, String userId) {
        List<LicenseKey> licenses = new ArrayList<>();
        
        for (OrderItem item : items) {
            for (int i = 0; i < item.getQuantity(); i++) {
                String keyString = generateUniqueKey();
                
                LicenseKey license = LicenseKey.builder()
                        .orderItem(item)
                        .productId(item.getProductId())
                        .userId(userId)
                        .keyString(keyString)
                        .status(LicenseStatus.ACTIVE)
                        .build();
                
                licenses.add(licenseKeyRepository.save(license));
            }
        }
        return licenses;
    }

    private String generateUniqueKey() {
        String key;
        do {
            key = generateKeyString();
        } while (licenseKeyRepository.existsByKeyString(key));
        return key;
    }

    private String generateKeyString() {
        StringBuilder sb = new StringBuilder(KEY_LENGTH + 4); // 4 hyphens
        for (int i = 0; i < KEY_LENGTH; i++) {
            if (i > 0 && i % 5 == 0) {
                sb.append("-");
            }
            sb.append(CHARACTERS.charAt(RANDOM.nextInt(CHARACTERS.length())));
        }
        return sb.toString();
    }
}

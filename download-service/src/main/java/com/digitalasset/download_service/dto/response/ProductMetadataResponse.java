package com.digitalasset.download_service.dto.response;

import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ProductMetadataResponse {
    UUID productId;
    String title;
    String status; // ACTIVE, PENDING
    String internalLocationPath; // MinIO internal reference mapping
}

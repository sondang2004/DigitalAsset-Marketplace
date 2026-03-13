package com.digitalasset.product_service.dto.request;

import lombok.Data;

@Data
public class CreateReviewRequest {
    private int rating;
    private String comment;
}

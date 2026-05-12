package com.aidenwu.eslpanpan.taskproducer.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ProductPayload(
        @NotBlank String productName,
        @NotBlank String productCode,
        @NotBlank String price,
        String brand,
        String spec,
        String qrContent,
        String promoPrice
) {
}

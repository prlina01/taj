package com.wholesale.platform.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ProductResponse {
    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
    private Double weight;
    private String imagePath;
    private boolean onSale;
    private String categoryName;
    private Long categoryId;
    private List<FactorySimpleResponse> factories;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Getter @Setter
    @NoArgsConstructor @AllArgsConstructor
    @Builder
    public static class FactorySimpleResponse {
        private Long id;
        private String name;
    }
}

package com.wholesale.platform.dto;

import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ProductionDataPoint {
    private LocalDateTime timestamp;
    private Long quantity;
}

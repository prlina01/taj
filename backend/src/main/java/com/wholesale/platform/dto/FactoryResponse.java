package com.wholesale.platform.dto;

import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class FactoryResponse {
    private Long id;
    private String name;
    private String address;
    private String countryName;
    private Long countryId;
    private String cityName;
    private Long cityId;
    private Double latitude;
    private Double longitude;
    private List<String> imagePaths;
    private boolean online;
    private LocalDateTime lastHeartbeat;
    private LocalDateTime createdAt;
}

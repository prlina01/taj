package com.wholesale.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
public class FactoryRequest {
    @NotBlank(message = "Factory name is required")
    private String name;

    private String address;

    @NotNull(message = "Country is required")
    private Long countryId;

    @NotNull(message = "City is required")
    private Long cityId;

    @NotNull(message = "Latitude is required")
    private Double latitude;

    @NotNull(message = "Longitude is required")
    private Double longitude;
}

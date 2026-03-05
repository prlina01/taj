package com.wholesale.platform.controller;

import com.wholesale.platform.entity.City;
import com.wholesale.platform.entity.Country;
import com.wholesale.platform.repository.CityRepository;
import com.wholesale.platform.repository.CountryRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Location", description = "Countries and cities lookup")
public class LocationController {

    private final CountryRepository countryRepository;
    private final CityRepository cityRepository;

    @GetMapping("/countries")
    @Operation(summary = "Get All Countries")
    public ResponseEntity<List<Map<String, Object>>> getCountries() {
        List<Map<String, Object>> countries = countryRepository.findAll().stream()
                .map(c -> Map.<String, Object>of("id", c.getId(), "name", c.getName(), "code", c.getCode()))
                .collect(Collectors.toList());
        return ResponseEntity.ok(countries);
    }

    @GetMapping("/countries/{countryId}/cities")
    @Operation(summary = "Get Cities by Country")
    public ResponseEntity<List<Map<String, Object>>> getCities(@PathVariable("countryId") Long countryId) {
        List<Map<String, Object>> cities = cityRepository.findByCountryId(countryId).stream()
                .map(c -> Map.<String, Object>of("id", c.getId(), "name", c.getName()))
                .collect(Collectors.toList());
        return ResponseEntity.ok(cities);
    }
}

package com.wholesale.platform.controller;

import com.wholesale.platform.dto.*;
import com.wholesale.platform.service.FactoryService;
import com.wholesale.platform.service.InfluxDBService;
import com.wholesale.platform.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/factories")
@RequiredArgsConstructor
@Tag(name = "Factory Management", description = "CRUD, search, and production review for factories")
public class FactoryController {

    private final FactoryService factoryService;
    private final ProductService productService;
    private final InfluxDBService influxDBService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Create Factory")
    public ResponseEntity<FactoryResponse> createFactory(
            @Valid @RequestPart("data") FactoryRequest request,
            @RequestPart(value = "images", required = false) List<MultipartFile> images) {
        return ResponseEntity.ok(factoryService.createFactory(request, images));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Update Factory")
    public ResponseEntity<FactoryResponse> updateFactory(
            @PathVariable("id") Long id,
            @Valid @RequestPart("data") FactoryRequest request,
            @RequestPart(value = "images", required = false) List<MultipartFile> images) {
        return ResponseEntity.ok(factoryService.updateFactory(id, request, images));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Get Factory by ID")
    public ResponseEntity<FactoryResponse> getFactory(@PathVariable("id") Long id) {
        return ResponseEntity.ok(factoryService.getFactory(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Delete Factory")
    public ResponseEntity<Map<String, String>> deleteFactory(@PathVariable("id") Long id) {
        factoryService.deleteFactory(id);
        return ResponseEntity.ok(Map.of("message", "Factory deleted successfully"));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Search Factories")
    public ResponseEntity<Page<FactoryResponse>> searchFactories(
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(factoryService.searchFactories(search,
                PageRequest.of(page, size, Sort.by("createdAt").descending())));
    }

    // ========== Production Review (5.10) ==========

    @GetMapping("/{id}/products")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Get Products by Factory", description = "Get all products produced in this factory")
    public ResponseEntity<List<ProductResponse>> getFactoryProducts(@PathVariable("id") Long id) {
        return ResponseEntity.ok(productService.getProductsByFactory(id));
    }

    @GetMapping("/{factoryId}/products/{productId}/production")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Get Production Data", description = "Get production data for a product in a factory over a time period")
    public ResponseEntity<List<ProductionDataPoint>> getProductionData(
            @PathVariable("factoryId") Long factoryId,
            @PathVariable("productId") Long productId,
            @RequestParam(name = "period", required = false) String period,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {

        LocalDateTime now = LocalDateTime.now();

        // Determine time range based on period or custom dates
        if (from == null || to == null) {
            if (period == null) period = "7d";
            to = now;
            switch (period) {
                case "7d":
                    from = now.minusDays(7);
                    break;
                case "30d":
                    from = now.minusDays(30);
                    break;
                case "3m":
                    from = now.minusMonths(3);
                    break;
                case "6m":
                    from = now.minusMonths(6);
                    break;
                case "1y":
                    from = now.minusYears(1);
                    break;
                default:
                    from = now.minusDays(7);
                    break;
            }
        }

        // Validate custom range (max 1 year)
        if (java.time.Duration.between(from, to).toDays() > 366) {
            throw new RuntimeException("Date range cannot exceed 1 year");
        }

        String aggregateWindow = InfluxDBService.determineAggregateWindow(from, to);
        List<ProductionDataPoint> data = influxDBService.getProductionData(
                factoryId, productId, from, to, aggregateWindow);

        return ResponseEntity.ok(data);
    }
}

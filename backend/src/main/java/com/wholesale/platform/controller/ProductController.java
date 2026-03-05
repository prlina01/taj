package com.wholesale.platform.controller;

import com.wholesale.platform.dto.*;
import com.wholesale.platform.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Tag(name = "Product Management", description = "CRUD and search for products")
public class ProductController {

    private final ProductService productService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Create Product")
    public ResponseEntity<ProductResponse> createProduct(
            @Valid @RequestPart("data") ProductRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image) {
        return ResponseEntity.ok(productService.createProduct(request, image));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Update Product")
    public ResponseEntity<ProductResponse> updateProduct(
            @PathVariable("id") Long id,
            @Valid @RequestPart("data") ProductRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image) {
        return ResponseEntity.ok(productService.updateProduct(id, request, image));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Get Product by ID")
    public ResponseEntity<ProductResponse> getProduct(@PathVariable("id") Long id) {
        return ResponseEntity.ok(productService.getProduct(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Delete Product")
    public ResponseEntity<Map<String, String>> deleteProduct(@PathVariable("id") Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.ok(Map.of("message", "Product deleted successfully"));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Search Products", description = "Search products with filters")
    public ResponseEntity<Page<ProductResponse>> searchProducts(
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @RequestParam(name = "onSale", required = false) Boolean onSale,
            @RequestParam(name = "minPrice", required = false) BigDecimal minPrice,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "sortBy", defaultValue = "createdAt") String sortBy,
            @RequestParam(name = "sortDir", defaultValue = "desc") String sortDir) {
        Sort sort = sortDir.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        return ResponseEntity.ok(productService.searchProducts(
                search, categoryId, onSale, minPrice, maxPrice,
                PageRequest.of(page, size, sort)));
    }

    @PatchMapping("/{id}/toggle-sale")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Toggle Product Sale Status")
    public ResponseEntity<ProductResponse> toggleOnSale(@PathVariable("id") Long id) {
        return ResponseEntity.ok(productService.toggleOnSale(id));
    }

    // Categories
    @GetMapping("/categories")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Get All Categories")
    public ResponseEntity<List<CategoryResponse>> getCategories() {
        return ResponseEntity.ok(productService.getAllCategories());
    }

    @PostMapping("/categories")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Create Category")
    public ResponseEntity<CategoryResponse> createCategory(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(productService.createCategory(body.get("name"), body.get("description")));
    }

    @DeleteMapping("/categories/{id}")
    @PreAuthorize("hasAnyRole('SUPER_MANAGER', 'MANAGER')")
    @Operation(summary = "Delete Category")
    public ResponseEntity<Map<String, String>> deleteCategory(@PathVariable("id") Long id) {
        productService.deleteCategory(id);
        return ResponseEntity.ok(Map.of("message", "Category deleted successfully"));
    }
}

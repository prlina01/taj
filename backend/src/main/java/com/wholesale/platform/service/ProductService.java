package com.wholesale.platform.service;

import com.wholesale.platform.dto.*;
import com.wholesale.platform.entity.Category;
import com.wholesale.platform.entity.Factory;
import com.wholesale.platform.entity.Product;
import com.wholesale.platform.repository.CategoryRepository;
import com.wholesale.platform.repository.FactoryRepository;
import com.wholesale.platform.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final FactoryRepository factoryRepository;
    private final FileStorageService fileStorageService;

        @Transactional
        @Caching(evict = {
            @CacheEvict(cacheNames = "productsByFactory", allEntries = true)
        })
    public ProductResponse createProduct(ProductRequest request, MultipartFile image) {
        Product product = new Product();
        mapRequestToProduct(request, product);

        String imagePath = null;

        if (image != null && !image.isEmpty()) {
            imagePath = fileStorageService.storeFile(image, "products");
            product.setImagePath(imagePath);
        }

        try {
            product = productRepository.save(product);
        } catch (RuntimeException ex) {
            if (imagePath != null) {
                try {
                    fileStorageService.deleteFile(imagePath);
                } catch (RuntimeException cleanupEx) {
                    log.warn("Failed to cleanup product image {} after save failure", imagePath, cleanupEx);
                }
            }
            throw ex;
        }

        return toProductResponse(product);
    }

        @Transactional
        @Caching(evict = {
            @CacheEvict(cacheNames = "productById", key = "#id"),
            @CacheEvict(cacheNames = "productsByFactory", allEntries = true)
        })
    public ProductResponse updateProduct(Long id, ProductRequest request, MultipartFile image) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        mapRequestToProduct(request, product);

        String oldImagePath = product.getImagePath();
        String newImagePath = null;

        if (image != null && !image.isEmpty()) {
            newImagePath = fileStorageService.storeFile(image, "products");
            product.setImagePath(newImagePath);
        }

        try {
            product = productRepository.save(product);
        } catch (RuntimeException ex) {
            if (newImagePath != null) {
                try {
                    fileStorageService.deleteFile(newImagePath);
                } catch (RuntimeException cleanupEx) {
                    log.warn("Failed to cleanup new product image {} after update failure", newImagePath, cleanupEx);
                }
            }
            throw ex;
        }

        if (newImagePath != null && oldImagePath != null && !oldImagePath.equals(newImagePath)) {
            try {
                fileStorageService.deleteFile(oldImagePath);
            } catch (RuntimeException cleanupEx) {
                log.warn("Failed to delete old product image {} after successful update", oldImagePath, cleanupEx);
            }
        }

        return toProductResponse(product);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "productById", key = "#id")
    public ProductResponse getProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        return toProductResponse(product);
    }

        @Transactional
        @Caching(evict = {
            @CacheEvict(cacheNames = "productById", key = "#id"),
            @CacheEvict(cacheNames = "productsByFactory", allEntries = true)
        })
    public void deleteProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        String imagePath = product.getImagePath();
        productRepository.delete(product);

        if (imagePath != null) {
            try {
                fileStorageService.deleteFile(imagePath);
            } catch (RuntimeException cleanupEx) {
                log.warn("Failed to delete product image {} after product deletion", imagePath, cleanupEx);
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> searchProducts(String search, Long categoryId,
                                                 Boolean onSale, BigDecimal minPrice,
                                                 BigDecimal maxPrice, Pageable pageable) {
        String normalizedSearch = search == null ? "" : search.trim();
        return productRepository.searchProducts(normalizedSearch, categoryId, onSale, minPrice, maxPrice, pageable)
                .map(this::toProductResponse);
    }

        @Transactional
        @Caching(evict = {
            @CacheEvict(cacheNames = "productById", key = "#id"),
            @CacheEvict(cacheNames = "productsByFactory", allEntries = true)
        })
    public ProductResponse toggleOnSale(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        product.setOnSale(!product.isOnSale());
        product = productRepository.save(product);
        return toProductResponse(product);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "productsByFactory", key = "#factoryId")
    public List<ProductResponse> getProductsByFactory(Long factoryId) {
        return productRepository.findByFactoryId(factoryId).stream()
                .map(this::toProductResponse)
                .collect(Collectors.toList());
    }

    // Categories
    @Transactional
    @CacheEvict(cacheNames = "categoriesAll", allEntries = true)
    public CategoryResponse createCategory(String name, String description) {
        if (categoryRepository.existsByName(name)) {
            throw new RuntimeException("Category already exists");
        }
        Category category = Category.builder().name(name).description(description).build();
        category = categoryRepository.save(category);
        return CategoryResponse.builder()
                .id(category.getId()).name(category.getName()).description(category.getDescription())
                .build();
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "categoriesAll")
    public List<CategoryResponse> getAllCategories() {
        return categoryRepository.findAll().stream()
                .map(c -> CategoryResponse.builder()
                        .id(c.getId()).name(c.getName()).description(c.getDescription()).build())
                .collect(Collectors.toList());
    }

    @Transactional
    @CacheEvict(cacheNames = "categoriesAll", allEntries = true)
    public void deleteCategory(Long id) {
        categoryRepository.deleteById(id);
    }

    private void mapRequestToProduct(ProductRequest request, Product product) {
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setWeight(request.getWeight());
        product.setOnSale(request.isOnSale());

        if (request.getCategoryId() != null) {
            Category category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new RuntimeException("Category not found"));
            product.setCategory(category);
        }

        if (request.getFactoryIds() != null && !request.getFactoryIds().isEmpty()) {
            Set<Factory> factories = new HashSet<>(factoryRepository.findAllById(request.getFactoryIds()));
            product.setFactories(factories);
        }
    }

    private ProductResponse toProductResponse(Product product) {
        List<ProductResponse.FactorySimpleResponse> factoryResponses = product.getFactories().stream()
                .map(f -> ProductResponse.FactorySimpleResponse.builder()
                        .id(f.getId()).name(f.getName()).build())
                .collect(Collectors.toList());

        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .price(product.getPrice())
                .weight(product.getWeight())
                .imagePath(product.getImagePath())
                .onSale(product.isOnSale())
                .categoryName(product.getCategory() != null ? product.getCategory().getName() : null)
                .categoryId(product.getCategory() != null ? product.getCategory().getId() : null)
                .factories(factoryResponses)
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }
}

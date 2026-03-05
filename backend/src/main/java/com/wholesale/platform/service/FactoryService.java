package com.wholesale.platform.service;

import com.wholesale.platform.dto.*;
import com.wholesale.platform.entity.City;
import com.wholesale.platform.entity.Country;
import com.wholesale.platform.entity.Factory;
import com.wholesale.platform.repository.CityRepository;
import com.wholesale.platform.repository.CountryRepository;
import com.wholesale.platform.repository.FactoryRepository;
import com.wholesale.platform.repository.ProductRepository;
import com.wholesale.platform.entity.Product;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class FactoryService {

    private final FactoryRepository factoryRepository;
    private final CountryRepository countryRepository;
    private final CityRepository cityRepository;
    private final ProductRepository productRepository;
    private final FileStorageService fileStorageService;
    private final InfluxDBService influxDBService;

    @Value("${app.heartbeat.timeout-seconds}")
    private int heartbeatTimeoutSeconds;

    @Transactional
    @CacheEvict(cacheNames = "factoryById", allEntries = true)
    public FactoryResponse createFactory(FactoryRequest request, List<MultipartFile> images) {
        Country country = countryRepository.findById(request.getCountryId())
                .orElseThrow(() -> new RuntimeException("Country not found"));
        City city = cityRepository.findById(request.getCityId())
                .orElseThrow(() -> new RuntimeException("City not found"));

        Factory factory = Factory.builder()
                .name(request.getName())
                .address(request.getAddress())
                .country(country)
                .city(city)
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .online(false)
                .imagePaths(new ArrayList<>())
                .build();

        List<String> newlyStoredPaths = new ArrayList<>();

        if (images != null) {
            for (MultipartFile image : images) {
                if (!image.isEmpty()) {
                    String path = fileStorageService.storeFile(image, "factories");
                    newlyStoredPaths.add(path);
                    factory.getImagePaths().add(path);
                }
            }
        }

        try {
            factory = factoryRepository.save(factory);
        } catch (RuntimeException ex) {
            for (String path : newlyStoredPaths) {
                try {
                    fileStorageService.deleteFile(path);
                } catch (RuntimeException cleanupEx) {
                    log.warn("Failed to cleanup factory image {} after save failure", path, cleanupEx);
                }
            }
            throw ex;
        }

        return toFactoryResponse(factory);
    }

    @Transactional
    @CacheEvict(cacheNames = "factoryById", key = "#id")
    public FactoryResponse updateFactory(Long id, FactoryRequest request, List<MultipartFile> newImages) {
        Factory factory = factoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Factory not found"));

        Country country = countryRepository.findById(request.getCountryId())
                .orElseThrow(() -> new RuntimeException("Country not found"));
        City city = cityRepository.findById(request.getCityId())
                .orElseThrow(() -> new RuntimeException("City not found"));

        factory.setName(request.getName());
        factory.setAddress(request.getAddress());
        factory.setCountry(country);
        factory.setCity(city);
        factory.setLatitude(request.getLatitude());
        factory.setLongitude(request.getLongitude());

        List<String> oldImagePaths = new ArrayList<>(factory.getImagePaths());
        List<String> newlyStoredPaths = new ArrayList<>();

        if (newImages != null && !newImages.isEmpty()) {
            List<String> replacementPaths = new ArrayList<>();

            for (MultipartFile image : newImages) {
                if (!image.isEmpty()) {
                    String path = fileStorageService.storeFile(image, "factories");
                    newlyStoredPaths.add(path);
                    replacementPaths.add(path);
                }
            }

            factory.setImagePaths(replacementPaths);
        }

        try {
            factory = factoryRepository.save(factory);
        } catch (RuntimeException ex) {
            for (String path : newlyStoredPaths) {
                try {
                    fileStorageService.deleteFile(path);
                } catch (RuntimeException cleanupEx) {
                    log.warn("Failed to cleanup new factory image {} after update failure", path, cleanupEx);
                }
            }
            throw ex;
        }

        if (newImages != null && !newImages.isEmpty()) {
            for (String oldPath : oldImagePaths) {
                try {
                    fileStorageService.deleteFile(oldPath);
                } catch (RuntimeException cleanupEx) {
                    log.warn("Failed to delete old factory image {} after successful update", oldPath, cleanupEx);
                }
            }
        }

        return toFactoryResponse(factory);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "factoryById", key = "#id")
    public FactoryResponse getFactory(Long id) {
        Factory factory = factoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Factory not found"));
        return toFactoryResponse(factory);
    }

    @Transactional
        @Caching(evict = {
            @CacheEvict(cacheNames = "factoryById", key = "#id"),
            @CacheEvict(cacheNames = "productsByFactory", allEntries = true),
            @CacheEvict(cacheNames = "productById", allEntries = true)
        })
    public void deleteFactory(Long id) {
        Factory factory = factoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Factory not found"));

        List<String> imagePaths = new ArrayList<>(factory.getImagePaths());

        List<Product> relatedProducts = productRepository.findByFactoryId(id);
        for (Product product : relatedProducts) {
            product.getFactories().removeIf(existingFactory -> existingFactory.getId().equals(id));
        }
        if (!relatedProducts.isEmpty()) {
            productRepository.saveAll(relatedProducts);
        }

        factoryRepository.delete(factory);

        for (String imagePath : imagePaths) {
            try {
                fileStorageService.deleteFile(imagePath);
            } catch (RuntimeException cleanupEx) {
                log.warn("Failed to delete factory image {} after factory deletion", imagePath, cleanupEx);
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<FactoryResponse> searchFactories(String search, Pageable pageable) {
        String normalizedSearch = search == null ? "" : search.trim();
        return factoryRepository.searchFactories(normalizedSearch, pageable)
                .map(this::toFactoryResponse);
    }

    @Transactional
    public void processHeartbeat(Long factoryId) {
        Factory factory = factoryRepository.findById(factoryId).orElse(null);
        if (factory == null) return;

        boolean wasOffline = !factory.isOnline();
        factory.setOnline(true);
        factory.setLastHeartbeat(LocalDateTime.now());
        try {
            factoryRepository.save(factory);
        } catch (ObjectOptimisticLockingFailureException ex) {
            log.debug("Heartbeat update race for factory {}: {}", factoryId, ex.getMessage());
            return;
        }

        // Write to InfluxDB
        influxDBService.writeFactoryStatus(factoryId, true);

        if (wasOffline) {
            influxDBService.writeFactoryStateChange(factoryId, "online");
        }
    }

    /**
     * Scheduled task to check for factories that haven't sent a heartbeat
     * within the timeout period and mark them as offline.
     */
    @Scheduled(fixedRate = 15000) // Check every 15 seconds
    public void checkHeartbeats() {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(heartbeatTimeoutSeconds);
        List<Factory> staleFactories = factoryRepository.findOnlineWithHeartbeatBefore(threshold);

        for (Factory factory : staleFactories) {
            try {
                int updated = factoryRepository.markOfflineIfHeartbeatStale(factory.getId(), threshold);
                if (updated == 0) {
                    log.debug("Offline check race for factory {}: already updated by another transaction", factory.getId());
                    continue;
                }
            } catch (RuntimeException ex) {
                log.warn("Error while marking factory {} offline: {}", factory.getId(), ex.getMessage());
                continue;
            }
            influxDBService.writeFactoryStatus(factory.getId(), false);
            influxDBService.writeFactoryStateChange(factory.getId(), "offline");
        }
    }

    private FactoryResponse toFactoryResponse(Factory factory) {
        return FactoryResponse.builder()
                .id(factory.getId())
                .name(factory.getName())
                .address(factory.getAddress())
                .countryName(factory.getCountry() != null ? factory.getCountry().getName() : null)
                .countryId(factory.getCountry() != null ? factory.getCountry().getId() : null)
                .cityName(factory.getCity() != null ? factory.getCity().getName() : null)
                .cityId(factory.getCity() != null ? factory.getCity().getId() : null)
                .latitude(factory.getLatitude())
                .longitude(factory.getLongitude())
                .imagePaths(factory.getImagePaths() == null ? List.of() : new ArrayList<>(factory.getImagePaths()))
                .online(factory.isOnline())
                .lastHeartbeat(factory.getLastHeartbeat())
                .createdAt(factory.getCreatedAt())
                .build();
    }
}

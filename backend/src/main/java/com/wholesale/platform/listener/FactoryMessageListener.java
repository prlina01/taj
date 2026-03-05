package com.wholesale.platform.listener;

import com.wholesale.platform.config.RabbitMQConfig;
import com.wholesale.platform.entity.Factory;
import com.wholesale.platform.entity.Product;
import com.wholesale.platform.entity.ProductionRecord;
import com.wholesale.platform.repository.FactoryRepository;
import com.wholesale.platform.repository.ProductRepository;
import com.wholesale.platform.repository.ProductionRecordRepository;
import com.wholesale.platform.service.FactoryService;
import com.wholesale.platform.service.InfluxDBService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class FactoryMessageListener {

    private final FactoryService factoryService;
    private final FactoryRepository factoryRepository;
    private final ProductRepository productRepository;
    private final ProductionRecordRepository productionRecordRepository;
    private final InfluxDBService influxDBService;

    @RabbitListener(queues = RabbitMQConfig.FACTORY_HEARTBEAT_QUEUE)
    public void handleHeartbeat(Map<String, Object> message) {
        try {
            Long factoryId = ((Number) message.get("factoryId")).longValue();
            log.info("Received heartbeat from factory {}", factoryId);
            factoryService.processHeartbeat(factoryId);
        } catch (Exception e) {
            log.error("Error processing heartbeat: {}", e.getMessage());
        }
    }

    @RabbitListener(queues = RabbitMQConfig.FACTORY_PRODUCTION_QUEUE)
    @Transactional
    public void handleProductionReport(Map<String, Object> message) {
        try {
            Long factoryId = ((Number) message.get("factoryId")).longValue();
            LocalDateTime producedAt = resolveProducedAt(message.get("timestamp"));
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> productions = (List<Map<String, Object>>) message.get("productions");

            Factory factory = factoryRepository.findById(factoryId).orElse(null);
            if (factory == null) {
                log.warn("Received production report from unknown factory {}", factoryId);
                return;
            }

            log.info("Received production report from factory {} with {} items", factoryId, productions.size());

            for (Map<String, Object> prod : productions) {
                Long productId = ((Number) prod.get("productId")).longValue();
                int quantity = ((Number) prod.get("quantity")).intValue();

                Product product = productRepository.findById(productId).orElse(null);
                if (product == null) {
                    log.warn("Unknown product {} in production report from factory {}", productId, factoryId);
                    continue;
                }

                // Save to relational DB
                ProductionRecord record = ProductionRecord.builder()
                        .factory(factory)
                        .product(product)
                        .quantity(quantity)
                        .producedAt(producedAt)
                        .build();
                productionRecordRepository.save(record);

                // Save to InfluxDB
                influxDBService.writeProductionData(factoryId, productId, quantity, producedAt);
            }
        } catch (Exception e) {
            log.error("Error processing production report: {}", e.getMessage(), e);
        }
    }

    private LocalDateTime resolveProducedAt(Object timestamp) {
        if (timestamp == null) {
            return LocalDateTime.now();
        }

        if (timestamp instanceof String) {
            String value = (String) timestamp;
            try {
                return OffsetDateTime.parse(value).toLocalDateTime();
            } catch (DateTimeParseException ignored) {
            }

            try {
                return Instant.parse(value).atZone(ZoneId.systemDefault()).toLocalDateTime();
            } catch (DateTimeParseException ignored) {
            }

            try {
                return LocalDateTime.parse(value);
            } catch (DateTimeParseException ignored) {
            }
        }

        return LocalDateTime.now();
    }
}

package com.wholesale.platform.service;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.QueryApi;
import com.influxdb.client.WriteApiBlocking;
import com.influxdb.client.domain.WritePrecision;
import com.influxdb.client.write.Point;
import com.influxdb.query.FluxRecord;
import com.influxdb.query.FluxTable;
import com.wholesale.platform.dto.ProductionDataPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InfluxDBService {

    private final InfluxDBClient influxDBClient;

    @Value("${app.influxdb.bucket}")
    private String bucket;

    @Value("${app.influxdb.org}")
    private String org;

    // ========== WRITE METHODS ==========

    public void writeFactoryStatus(Long factoryId, boolean online) {
        WriteApiBlocking writeApi = influxDBClient.getWriteApiBlocking();
        Point point = Point.measurement("factory_status")
                .addTag("factory_id", String.valueOf(factoryId))
                .addField("online", online ? 1 : 0)
                .time(Instant.now(), WritePrecision.S);
        writeApi.writePoint(point);
    }

    public void writeFactoryStateChange(Long factoryId, String state) {
        WriteApiBlocking writeApi = influxDBClient.getWriteApiBlocking();
        Point point = Point.measurement("factory_state_change")
                .addTag("factory_id", String.valueOf(factoryId))
                .addField("state", state)
                .time(Instant.now(), WritePrecision.S);
        writeApi.writePoint(point);
    }

    public void writeProductionData(Long factoryId, Long productId, int quantity) {
        writeProductionData(factoryId, productId, quantity, LocalDateTime.now());
    }

    public void writeProductionData(Long factoryId, Long productId, int quantity, LocalDateTime producedAt) {
        WriteApiBlocking writeApi = influxDBClient.getWriteApiBlocking();
        Point point = Point.measurement("production")
                .addTag("factory_id", String.valueOf(factoryId))
                .addTag("product_id", String.valueOf(productId))
                .addField("quantity", quantity)
                .time(producedAt.toInstant(ZoneOffset.UTC), WritePrecision.S);
        writeApi.writePoint(point);
    }

    // ========== QUERY METHODS ==========

    public List<ProductionDataPoint> getProductionData(Long factoryId, Long productId,
                                                        LocalDateTime from, LocalDateTime to,
                                                        String aggregateWindow) {
                String flux = String.format(
                                "from(bucket: \"%s\")\n" +
                                "  |> range(start: %s, stop: %s)\n" +
                                "  |> filter(fn: (r) => r._measurement == \"production\")\n" +
                                "  |> filter(fn: (r) => r.factory_id == \"%d\")\n" +
                                "  |> filter(fn: (r) => r.product_id == \"%d\")\n" +
                                "  |> filter(fn: (r) => r._field == \"quantity\")\n" +
                                "  |> aggregateWindow(every: %s, fn: sum, createEmpty: true)\n" +
                                "  |> fill(value: 0)\n" +
                                "  |> yield(name: \"sum\")",
                bucket,
                from.toInstant(ZoneOffset.UTC).toString(),
                to.toInstant(ZoneOffset.UTC).toString(),
                factoryId,
                productId,
                aggregateWindow
        );

        return executeProductionQuery(flux);
    }

    private List<ProductionDataPoint> executeProductionQuery(String flux) {
        QueryApi queryApi = influxDBClient.getQueryApi();
        List<FluxTable> tables = queryApi.query(flux);
        List<ProductionDataPoint> results = new ArrayList<>();

        for (FluxTable table : tables) {
            for (FluxRecord record : table.getRecords()) {
                Instant time = record.getTime();
                Object value = record.getValue();
                if (time != null && value != null) {
                    results.add(ProductionDataPoint.builder()
                            .timestamp(LocalDateTime.ofInstant(time, ZoneId.systemDefault()))
                            .quantity(((Number) value).longValue())
                            .build());
                }
            }
        }

        return results;
    }

    /**
     * Determines the appropriate aggregation window based on the time range.
     */
    public static String determineAggregateWindow(LocalDateTime from, LocalDateTime to) {
        long days = java.time.Duration.between(from, to).toDays();
        if (days <= 7) {
            return "1d";
        } else if (days <= 30) {
            return "1d";
        } else if (days <= 90) {
            return "1w";
        } else if (days <= 180) {
            return "1w";
        } else {
            return "1mo";
        }
    }
}

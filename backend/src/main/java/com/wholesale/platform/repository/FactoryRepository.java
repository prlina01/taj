package com.wholesale.platform.repository;

import com.wholesale.platform.entity.Factory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface FactoryRepository extends JpaRepository<Factory, Long> {

    @Query("SELECT f FROM Factory f LEFT JOIN f.country co LEFT JOIN f.city ci WHERE " +
            "(LOWER(f.name) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "OR LOWER(COALESCE(f.address, '')) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "OR LOWER(COALESCE(co.name, '')) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "OR LOWER(COALESCE(ci.name, '')) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Factory> searchFactories(@Param("search") String search, Pageable pageable);

    @Query("SELECT f FROM Factory f WHERE f.online = true AND f.lastHeartbeat < :threshold")
    List<Factory> findOnlineWithHeartbeatBefore(@Param("threshold") LocalDateTime threshold);

    @Modifying
    @Transactional
    @Query("UPDATE Factory f SET f.online = false WHERE f.id = :factoryId AND f.online = true AND f.lastHeartbeat < :threshold")
    int markOfflineIfHeartbeatStale(@Param("factoryId") Long factoryId,
                                    @Param("threshold") LocalDateTime threshold);

        @Query(value = "SELECT factory_id, COUNT(product_id) FROM product_factories GROUP BY factory_id", nativeQuery = true)
        List<Object[]> findFactoryProductLinkCounts();
}

package com.viettel.erp.inventory.repository;

import com.viettel.erp.inventory.entity.Stock;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StockRepository extends JpaRepository<Stock, Long>, StockCustomRepository {

    Optional<Stock> findByWarehouseIdAndProductId(Long warehouseId, Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000")})
    @Query("SELECT s FROM Stock s WHERE s.warehouseId = :warehouseId AND s.productId = :productId")
    Optional<Stock> findByWarehouseIdAndProductIdForUpdate(@Param("warehouseId") Long warehouseId,
                                                           @Param("productId") Long productId);

    boolean existsByWarehouseIdAndQuantityGreaterThan(Long warehouseId, Long quantity);

    boolean existsByProductIdAndQuantityGreaterThan(Long productId, Long quantity);

    @Query("SELECT COALESCE(SUM(s.quantity), 0) FROM Stock s WHERE s.productId = :productId")
    long sumQuantityByProductId(@Param("productId") Long productId);
}

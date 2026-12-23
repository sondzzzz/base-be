package com.viettel.erp.inventory.repository;

import com.viettel.erp.inventory.entity.StockTrans;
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
public interface StockTransRepository extends JpaRepository<StockTrans, Long>, StockTransCustomRepository {

    Optional<StockTrans> findByTransCode(String transCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000")})
    @Query("SELECT t FROM StockTrans t WHERE t.transCode = :transCode")
    Optional<StockTrans> findByTransCodeForUpdate(@Param("transCode") String transCode);

    boolean existsByTransCode(String transCode);

    @Query("SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END FROM StockTrans t"
            + " WHERE t.status = 'DRAFT' AND (t.warehouseId = :warehouseId OR t.toWarehouseId = :warehouseId)")
    boolean existsDraftByWarehouseId(@Param("warehouseId") Long warehouseId);
}

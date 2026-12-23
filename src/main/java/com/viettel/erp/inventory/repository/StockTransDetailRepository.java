package com.viettel.erp.inventory.repository;

import com.viettel.erp.inventory.entity.StockTransDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockTransDetailRepository extends JpaRepository<StockTransDetail, Long> {

    List<StockTransDetail> findByTransIdOrderByDetailIdAsc(Long transId);

    void deleteByTransId(Long transId);

    @Query("SELECT CASE WHEN COUNT(d) > 0 THEN true ELSE false END FROM StockTransDetail d"
            + " WHERE d.productId = :productId"
            + " AND EXISTS (SELECT 1 FROM StockTrans t WHERE t.transId = d.transId AND t.status = 'DRAFT')")
    boolean existsDraftByProductId(@Param("productId") Long productId);
}

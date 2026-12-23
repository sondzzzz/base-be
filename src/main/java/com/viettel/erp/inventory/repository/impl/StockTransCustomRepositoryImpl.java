package com.viettel.erp.inventory.repository.impl;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.dto.StockTransSearchRequest;
import com.viettel.erp.inventory.dto.StockTransSummaryResponse;
import com.viettel.erp.inventory.repository.StockTransCustomRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class StockTransCustomRepositoryImpl implements StockTransCustomRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @SuppressWarnings("unchecked")
    public PageResponse<StockTransSummaryResponse> search(StockTransSearchRequest request) {
        LocalDateTime fromTs = request.getFromDate().atStartOfDay();
        LocalDateTime toExclusiveTs = request.getToDate().plusDays(1).atStartOfDay();

        StringBuilder where = new StringBuilder(
                " WHERE t.CREATED_DATE >= :fromTs AND t.CREATED_DATE < :toExclusiveTs");
        Map<String, Object> params = new HashMap<>();
        params.put("fromTs", Timestamp.valueOf(fromTs));
        params.put("toExclusiveTs", Timestamp.valueOf(toExclusiveTs));

        if (StringUtils.isNotBlank(request.getTransType())) {
            where.append(" AND t.TRANS_TYPE = :transType");
            params.put("transType", request.getTransType().trim().toUpperCase());
        }
        if (StringUtils.isNotBlank(request.getStatus())) {
            where.append(" AND t.STATUS = :status");
            params.put("status", request.getStatus().trim().toUpperCase());
        }
        if (StringUtils.isNotBlank(request.getWarehouseCode())) {
            where.append(" AND (w.WAREHOUSE_CODE = :warehouseCode OR tw.WAREHOUSE_CODE = :warehouseCode)");
            params.put("warehouseCode", request.getWarehouseCode().trim().toUpperCase());
        }
        if (StringUtils.isNotBlank(request.getProductCode())) {
            where.append(" AND EXISTS ("
                    + "   SELECT 1 FROM STOCK_TRANS_DETAIL df"
                    + "   JOIN PRODUCT pf ON pf.PRODUCT_ID = df.PRODUCT_ID"
                    + "   WHERE df.TRANS_ID = t.TRANS_ID AND pf.PRODUCT_CODE = :productCode"
                    + " )");
            params.put("productCode", request.getProductCode().trim().toUpperCase());
        }

        String joins = " FROM STOCK_TRANS t"
                + " JOIN WAREHOUSE w ON w.WAREHOUSE_ID = t.WAREHOUSE_ID"
                + " LEFT JOIN WAREHOUSE tw ON tw.WAREHOUSE_ID = t.TO_WAREHOUSE_ID";

        Query countQuery = this.entityManager.createNativeQuery("SELECT COUNT(*)" + joins + where);
        params.forEach(countQuery::setParameter);
        long total = ((Number) countQuery.getSingleResult()).longValue();
        if (total == 0) {
            return new PageResponse<>(List.of(), request.getPage(), request.getSize(), 0);
        }

        String dataSql = "SELECT t.TRANS_ID, t.TRANS_CODE, t.TRANS_TYPE, w.WAREHOUSE_CODE,"
                + " tw.WAREHOUSE_CODE AS TO_WAREHOUSE_CODE, t.STATUS, t.NOTE, t.CREATED_DATE, t.CONFIRMED_DATE,"
                + " COALESCE(agg.LINE_COUNT, 0) AS LINE_COUNT,"
                + " COALESCE(agg.TOTAL_QTY, 0) AS TOTAL_QTY"
                + joins
                + " LEFT JOIN ("
                + "   SELECT TRANS_ID, COUNT(*) AS LINE_COUNT, SUM(QUANTITY) AS TOTAL_QTY"
                + "   FROM STOCK_TRANS_DETAIL"
                + "   GROUP BY TRANS_ID"
                + " ) agg ON agg.TRANS_ID = t.TRANS_ID"
                + where
                + " ORDER BY t.CREATED_DATE DESC, t.TRANS_ID DESC";

        Query dataQuery = this.entityManager.createNativeQuery(dataSql);
        params.forEach(dataQuery::setParameter);
        dataQuery.setFirstResult(request.getPage() * request.getSize());
        dataQuery.setMaxResults(request.getSize());

        List<Object[]> rows = dataQuery.getResultList();
        List<StockTransSummaryResponse> items = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            items.add(StockTransSummaryResponse.builder()
                    .transId(StockCustomRepositoryImpl.toLong(row[0]))
                    .transCode((String) row[1])
                    .transType((String) row[2])
                    .warehouseCode((String) row[3])
                    .toWarehouseCode((String) row[4])
                    .status((String) row[5])
                    .note((String) row[6])
                    .createdDate(StockCustomRepositoryImpl.toLocalDateTime(row[7]))
                    .confirmedDate(StockCustomRepositoryImpl.toLocalDateTime(row[8]))
                    .lineCount(StockCustomRepositoryImpl.toLong(row[9]))
                    .totalQuantity(StockCustomRepositoryImpl.toLong(row[10]))
                    .build());
        }
        return new PageResponse<>(items, request.getPage(), request.getSize(), total);
    }
}

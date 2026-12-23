package com.viettel.erp.inventory.repository.impl;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.dto.StockCardItemDTO;
import com.viettel.erp.inventory.dto.StockCardResponse;
import com.viettel.erp.inventory.dto.StockResponse;
import com.viettel.erp.inventory.dto.StockSearchRequest;
import com.viettel.erp.inventory.entity.Product;
import com.viettel.erp.inventory.entity.Warehouse;
import com.viettel.erp.inventory.repository.StockCustomRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class StockCustomRepositoryImpl implements StockCustomRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @SuppressWarnings("unchecked")
    public PageResponse<StockResponse> search(StockSearchRequest request) {
        StringBuilder fromWhere = new StringBuilder(
                " FROM STOCK s"
                        + " JOIN WAREHOUSE w ON w.WAREHOUSE_ID = s.WAREHOUSE_ID"
                        + " JOIN PRODUCT p ON p.PRODUCT_ID = s.PRODUCT_ID"
                        + " WHERE 1 = 1");
        Map<String, Object> params = new HashMap<>();

        if (request.isOnlyPositive()) {
            fromWhere.append(" AND s.QUANTITY > 0");
        }
        if (StringUtils.isNotBlank(request.getWarehouseCode())) {
            fromWhere.append(" AND w.WAREHOUSE_CODE = :warehouseCode");
            params.put("warehouseCode", request.getWarehouseCode().trim().toUpperCase());
        }
        if (StringUtils.isNotBlank(request.getProductCode())) {
            fromWhere.append(" AND p.PRODUCT_CODE = :productCode");
            params.put("productCode", request.getProductCode().trim().toUpperCase());
        }

        Query countQuery = this.entityManager.createNativeQuery("SELECT COUNT(*)" + fromWhere);
        params.forEach(countQuery::setParameter);
        long total = ((Number) countQuery.getSingleResult()).longValue();
        if (total == 0) {
            return new PageResponse<>(List.of(), request.getPage(), request.getSize(), 0);
        }

        String dataSql = "SELECT s.STOCK_ID, s.WAREHOUSE_ID, w.WAREHOUSE_CODE, w.NAME AS WAREHOUSE_NAME,"
                + " s.PRODUCT_ID, p.PRODUCT_CODE, p.NAME AS PRODUCT_NAME, p.UNIT,"
                + " s.QUANTITY, s.VERSION, s.UPDATED_DATE"
                + fromWhere
                + " ORDER BY w.WAREHOUSE_CODE ASC, p.PRODUCT_CODE ASC";

        Query dataQuery = this.entityManager.createNativeQuery(dataSql);
        params.forEach(dataQuery::setParameter);
        dataQuery.setFirstResult(request.getPage() * request.getSize());
        dataQuery.setMaxResults(request.getSize());

        List<Object[]> rows = dataQuery.getResultList();
        List<StockResponse> items = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            items.add(StockResponse.builder()
                    .stockId(toLong(row[0]))
                    .warehouseId(toLong(row[1]))
                    .warehouseCode((String) row[2])
                    .warehouseName((String) row[3])
                    .productId(toLong(row[4]))
                    .productCode((String) row[5])
                    .productName((String) row[6])
                    .unit((String) row[7])
                    .quantity(toLong(row[8]))
                    .version(toLong(row[9]))
                    .updatedDate(toLocalDateTime(row[10]))
                    .build());
        }
        return new PageResponse<>(items, request.getPage(), request.getSize(), total);
    }

    /**
     * Tính thẻ kho chỉ từ các phiếu CONFIRMED theo CONFIRMED_DATE.
     * Cột tồn sau phiếu được tính trực tiếp trong SQL bằng window function SUM(...) OVER (ORDER BY ...).
     * Phiếu TRANSFER được ghi nhận là xuất ở kho nguồn (WAREHOUSE_ID) và nhập ở kho đích (TO_WAREHOUSE_ID).
     */
    @Override
    @SuppressWarnings("unchecked")
    public StockCardResponse getStockCard(Warehouse warehouse, Product product, LocalDate fromDate, LocalDate toDate) {
        LocalDateTime fromTs = fromDate.atStartOfDay();
        LocalDateTime toExclusiveTs = toDate.plusDays(1).atStartOfDay();

        String openingSql = "SELECT COALESCE(SUM(m.IN_QTY - m.OUT_QTY), 0) FROM ("
                + " SELECT CASE WHEN t.TRANS_TYPE = 'IMPORT' THEN d.QUANTITY ELSE 0 END AS IN_QTY,"
                + "        CASE WHEN t.TRANS_TYPE IN ('EXPORT', 'TRANSFER') THEN d.QUANTITY ELSE 0 END AS OUT_QTY"
                + " FROM STOCK_TRANS t"
                + " JOIN STOCK_TRANS_DETAIL d ON d.TRANS_ID = t.TRANS_ID"
                + " WHERE t.STATUS = 'CONFIRMED'"
                + "   AND t.WAREHOUSE_ID = :warehouseId"
                + "   AND d.PRODUCT_ID = :productId"
                + "   AND t.CONFIRMED_DATE < :fromTs"
                + " UNION ALL"
                + " SELECT d.QUANTITY AS IN_QTY,"
                + "        0          AS OUT_QTY"
                + " FROM STOCK_TRANS t"
                + " JOIN STOCK_TRANS_DETAIL d ON d.TRANS_ID = t.TRANS_ID"
                + " WHERE t.STATUS = 'CONFIRMED'"
                + "   AND t.TRANS_TYPE = 'TRANSFER'"
                + "   AND t.TO_WAREHOUSE_ID = :warehouseId"
                + "   AND d.PRODUCT_ID = :productId"
                + "   AND t.CONFIRMED_DATE < :fromTs"
                + ") m";

        Query openingQuery = this.entityManager.createNativeQuery(openingSql);
        openingQuery.setParameter("warehouseId", warehouse.getWarehouseId());
        openingQuery.setParameter("productId", product.getProductId());
        openingQuery.setParameter("fromTs", Timestamp.valueOf(fromTs));
        long openingBalance = ((Number) openingQuery.getSingleResult()).longValue();

        String cardSql = "SELECT m.CONFIRMED_DATE, m.TRANS_CODE, m.TRANS_TYPE, m.IN_QTY, m.OUT_QTY,"
                + " :openingBalance + SUM(m.IN_QTY - m.OUT_QTY) OVER ("
                + "     ORDER BY m.CONFIRMED_DATE ASC, m.TRANS_ID ASC, m.MOV_ORDER ASC"
                + "     ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW"
                + " ) AS BALANCE_AFTER"
                + " FROM ("
                + "   SELECT t.TRANS_ID, 1 AS MOV_ORDER, t.CONFIRMED_DATE, t.TRANS_CODE, t.TRANS_TYPE,"
                + "          CASE WHEN t.TRANS_TYPE = 'IMPORT' THEN d.QUANTITY ELSE 0 END AS IN_QTY,"
                + "          CASE WHEN t.TRANS_TYPE IN ('EXPORT', 'TRANSFER') THEN d.QUANTITY ELSE 0 END AS OUT_QTY"
                + "   FROM STOCK_TRANS t"
                + "   JOIN STOCK_TRANS_DETAIL d ON d.TRANS_ID = t.TRANS_ID"
                + "   WHERE t.STATUS = 'CONFIRMED'"
                + "     AND t.WAREHOUSE_ID = :warehouseId"
                + "     AND d.PRODUCT_ID = :productId"
                + "     AND t.CONFIRMED_DATE >= :fromTs"
                + "     AND t.CONFIRMED_DATE < :toExclusiveTs"
                + "   UNION ALL"
                + "   SELECT t.TRANS_ID, 2 AS MOV_ORDER, t.CONFIRMED_DATE, t.TRANS_CODE, t.TRANS_TYPE,"
                + "          d.QUANTITY AS IN_QTY,"
                + "          0          AS OUT_QTY"
                + "   FROM STOCK_TRANS t"
                + "   JOIN STOCK_TRANS_DETAIL d ON d.TRANS_ID = t.TRANS_ID"
                + "   WHERE t.STATUS = 'CONFIRMED'"
                + "     AND t.TRANS_TYPE = 'TRANSFER'"
                + "     AND t.TO_WAREHOUSE_ID = :warehouseId"
                + "     AND d.PRODUCT_ID = :productId"
                + "     AND t.CONFIRMED_DATE >= :fromTs"
                + "     AND t.CONFIRMED_DATE < :toExclusiveTs"
                + " ) m"
                + " ORDER BY m.CONFIRMED_DATE ASC, m.TRANS_ID ASC, m.MOV_ORDER ASC";

        Query cardQuery = this.entityManager.createNativeQuery(cardSql);
        cardQuery.setParameter("openingBalance", openingBalance);
        cardQuery.setParameter("warehouseId", warehouse.getWarehouseId());
        cardQuery.setParameter("productId", product.getProductId());
        cardQuery.setParameter("fromTs", Timestamp.valueOf(fromTs));
        cardQuery.setParameter("toExclusiveTs", Timestamp.valueOf(toExclusiveTs));

        List<Object[]> rows = cardQuery.getResultList();
        List<StockCardItemDTO> items = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            items.add(StockCardItemDTO.builder()
                    .confirmedDate(toLocalDateTime(row[0]))
                    .transCode((String) row[1])
                    .transType((String) row[2])
                    .importQuantity(toLong(row[3]))
                    .exportQuantity(toLong(row[4]))
                    .balanceAfter(toLong(row[5]))
                    .build());
        }

        long closingBalance = items.isEmpty() ? openingBalance : items.get(items.size() - 1).getBalanceAfter();
        return StockCardResponse.builder()
                .warehouseCode(warehouse.getWarehouseCode())
                .warehouseName(warehouse.getName())
                .productCode(product.getProductCode())
                .productName(product.getName())
                .unit(product.getUnit())
                .fromDate(fromDate)
                .toDate(toDate)
                .openingBalance(openingBalance)
                .items(items)
                .closingBalance(closingBalance)
                .build();
    }

    static Long toLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    static LocalDateTime toLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (value instanceof oracle.sql.TIMESTAMP oracleTs) {
            try {
                return oracleTs.timestampValue().toLocalDateTime();
            } catch (SQLException ex) {
                throw new IllegalStateException("Không thể chuyển đổi giá trị TIMESTAMP của Oracle", ex);
            }
        }
        throw new IllegalArgumentException("Không thể chuyển đổi kiểu thời gian: " + value.getClass().getName());
    }
}

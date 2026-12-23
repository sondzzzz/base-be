package com.viettel.erp.inventory;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.dto.StockCardRequest;
import com.viettel.erp.inventory.dto.StockCardResponse;
import com.viettel.erp.inventory.dto.StockTransSearchRequest;
import com.viettel.erp.inventory.dto.StockTransSummaryResponse;
import com.viettel.erp.inventory.entity.Product;
import com.viettel.erp.inventory.entity.Stock;
import com.viettel.erp.inventory.entity.Warehouse;
import com.viettel.erp.inventory.repository.ProductRepository;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransDetailRepository;
import com.viettel.erp.inventory.repository.StockTransRepository;
import com.viettel.erp.inventory.repository.WarehouseRepository;
import com.viettel.erp.inventory.service.StockService;
import com.viettel.erp.inventory.service.StockTransService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Đối chiếu thẻ kho (tính bằng SQL window function) với {@code STOCK.QUANTITY} trên tập dữ liệu mẫu
 * (3 kho, 200 sản phẩm, ~2.000 phiếu trải trong 6 tháng gần nhất).
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "oracle.it", matches = "true")
class StockCardReconciliationIntegrationTest {

    @Autowired
    private StockService stockService;
    @Autowired
    private StockTransService stockTransService;
    @Autowired
    private WarehouseRepository warehouseRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private StockRepository stockRepository;
    @Autowired
    private StockTransRepository stockTransRepository;
    @Autowired
    private StockTransDetailRepository stockTransDetailRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        this.stockTransDetailRepository.deleteAll();
        this.stockTransRepository.deleteAll();
        this.stockRepository.deleteAll();
        this.productRepository.deleteAll();
        this.warehouseRepository.deleteAll();
    }

    @Test
    void duLieuMau2000Phieu_tonCuoiKyTheKhoKhopStockQuantity() {
        LocalDate today = LocalDate.now();
        LocalDateTime baseTs = today.minusDays(150).atTime(8, 0);

        // 1. Tạo 3 kho
        long[] whIds = new long[3];
        for (int i = 0; i < 3; i++) {
            Warehouse w = new Warehouse();
            w.setWarehouseCode(String.format("K%02d", i + 1));
            w.setName("Kho " + (i + 1));
            w.setStatus("ACTIVE");
            w.setCreatedDate(baseTs);
            whIds[i] = this.warehouseRepository.save(w).getWarehouseId();
        }

        // 2. Tạo 200 sản phẩm
        long[] prodIds = new long[200];
        for (int i = 0; i < 200; i++) {
            Product p = new Product();
            p.setProductCode(String.format("SP%03d", i + 1));
            p.setName("Sản phẩm " + (i + 1));
            p.setUnit("Cái");
            p.setStatus("ACTIVE");
            p.setCreatedDate(baseTs);
            prodIds[i] = this.productRepository.save(p).getProductId();
        }

        Map<String, Long> balances = new HashMap<>();

        // 3. Sinh 2.000 phiếu trong 150 ngày gần nhất (IMPORT, EXPORT, TRANSFER; CONFIRMED, DRAFT, CANCELLED)
        for (int t = 1; t <= 2000; t++) {
            String type;
            if (t <= 400) {
                type = "IMPORT";
            } else {
                int r = (t * 37) % 100;
                type = r < 40 ? "IMPORT" : (r < 80 ? "EXPORT" : "TRANSFER");
            }
            int whIdx = (t - 1) % 3;
            Integer toWhIdx = "TRANSFER".equals(type) ? (whIdx + 1) % 3 : null;
            String status = (t <= 400)
                    ? "CONFIRMED"
                    : (t % 15 == 0 ? "CANCELLED" : (t % 13 == 0 ? "DRAFT" : "CONFIRMED"));

            LocalDateTime created = baseTs.plusHours((long) t * 3500 / 2000).plusMinutes(t % 59);
            if (created.isAfter(today.atTime(23, 0))) {
                created = today.atTime(10, 0).minusMinutes(t % 180);
            }
            LocalDateTime confirmed = "CONFIRMED".equals(status) ? created.plusMinutes(5) : null;

            long transId = this.jdbcTemplate.queryForObject(
                    "SELECT STOCK_TRANS_SEQ.NEXTVAL FROM DUAL", Long.class);
            this.jdbcTemplate.update(
                    "INSERT INTO STOCK_TRANS (TRANS_ID, TRANS_CODE, TRANS_TYPE, WAREHOUSE_ID, TO_WAREHOUSE_ID,"
                            + " STATUS, NOTE, CREATED_DATE, CONFIRMED_DATE, VERSION) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    transId, String.format("T-%05d", t), type,
                    whIds[whIdx], toWhIdx != null ? whIds[toWhIdx] : null,
                    status, "Seed #" + t, Timestamp.valueOf(created),
                    confirmed != null ? Timestamp.valueOf(confirmed) : null,
                    "DRAFT".equals(status) ? 0L : 1L);

            int prodIdx = (t * 17) % 200;
            String srcKey = whIdx + ":" + prodIdx;
            long avail = balances.getOrDefault(srcKey, 0L);
            long qty = 10 + (t % 25);

            if ("CONFIRMED".equals(status) && !"IMPORT".equals(type)) {
                if (avail < qty) {
                    // Đổi thành IMPORT nếu kho chưa đủ để xuất/chuyển trong bộ dữ liệu mẫu
                    this.jdbcTemplate.update(
                            "UPDATE STOCK_TRANS SET TRANS_TYPE = 'IMPORT', TO_WAREHOUSE_ID = NULL"
                                    + " WHERE TRANS_ID = ?",
                            transId);
                    type = "IMPORT";
                    toWhIdx = null;
                }
            }

            long detailId = this.jdbcTemplate.queryForObject(
                    "SELECT STOCK_TRANS_DETAIL_SEQ.NEXTVAL FROM DUAL", Long.class);
            this.jdbcTemplate.update(
                    "INSERT INTO STOCK_TRANS_DETAIL (DETAIL_ID, TRANS_ID, PRODUCT_ID, QUANTITY) VALUES (?, ?, ?, ?)",
                    detailId, transId, prodIds[prodIdx], qty);

            if ("CONFIRMED".equals(status)) {
                if ("IMPORT".equals(type)) {
                    balances.put(srcKey, avail + qty);
                } else if ("EXPORT".equals(type)) {
                    balances.put(srcKey, avail - qty);
                } else {
                    balances.put(srcKey, avail - qty);
                    String dstKey = toWhIdx + ":" + prodIdx;
                    balances.put(dstKey, balances.getOrDefault(dstKey, 0L) + qty);
                }
            }
        }

        // 4. Đổ bảng STOCK từ balance
        for (Map.Entry<String, Long> entry : balances.entrySet()) {
            String[] parts = entry.getKey().split(":");
            Stock s = new Stock();
            s.setWarehouseId(whIds[Integer.parseInt(parts[0])]);
            s.setProductId(prodIds[Integer.parseInt(parts[1])]);
            s.setQuantity(entry.getValue());
            s.setUpdatedDate(LocalDateTime.now());
            this.stockRepository.save(s);
        }

        // 5. Đối chiếu thẻ kho (toDate = hôm nay) với STOCK.QUANTITY cho 30 cặp (kho, SP) đại diện
        List<Stock> allStocks = this.stockRepository.findAll();
        assertThat(allStocks).isNotEmpty();

        int checked = 0;
        for (Stock s : allStocks.subList(0, Math.min(30, allStocks.size()))) {
            String whCode = this.warehouseRepository.findById(s.getWarehouseId()).orElseThrow().getWarehouseCode();
            String prodCode = this.productRepository.findById(s.getProductId()).orElseThrow().getProductCode();

            StockCardRequest req = new StockCardRequest();
            req.setWarehouseCode(whCode);
            req.setProductCode(prodCode);
            req.setFromDate(today.minusMonths(2));
            req.setToDate(today);

            StockCardResponse card = this.stockService.getStockCard(req);
            assertThat(card.getClosingBalance())
                    .as("Tồn cuối kỳ thẻ kho phải khớp STOCK.QUANTITY cho %s/%s", whCode, prodCode)
                    .isEqualTo(s.getQuantity());
            checked++;
        }
        assertThat(checked).isGreaterThan(0);

        // 6. Kiểm tra API tra cứu danh sách phiếu có phân trang, lineCount, totalQuantity
        StockTransSearchRequest searchReq = new StockTransSearchRequest();
        searchReq.setFromDate(today.minusDays(10));
        searchReq.setToDate(today);
        searchReq.setPage(0);
        searchReq.setSize(20);
        PageResponse<StockTransSummaryResponse> page = this.stockTransService.search(searchReq);
        assertThat(page.getTotalElements()).isGreaterThan(0);
        assertThat(page.getItems()).allSatisfy(item -> {
            assertThat(item.getLineCount()).isGreaterThan(0L);
            assertThat(item.getTotalQuantity()).isGreaterThan(0L);
        });
    }
}

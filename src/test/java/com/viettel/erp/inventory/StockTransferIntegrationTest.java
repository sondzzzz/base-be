package com.viettel.erp.inventory;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.inventory.dto.ProductCreateRequest;
import com.viettel.erp.inventory.dto.StockCardRequest;
import com.viettel.erp.inventory.dto.StockCardResponse;
import com.viettel.erp.inventory.dto.StockTransCreateRequest;
import com.viettel.erp.inventory.dto.StockTransLineRequest;
import com.viettel.erp.inventory.dto.WarehouseCreateRequest;
import com.viettel.erp.inventory.repository.ProductRepository;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransDetailRepository;
import com.viettel.erp.inventory.repository.StockTransRepository;
import com.viettel.erp.inventory.repository.WarehouseRepository;
import com.viettel.erp.inventory.service.PessimisticStockTransConfirmService;
import com.viettel.erp.inventory.service.ProductService;
import com.viettel.erp.inventory.service.StockService;
import com.viettel.erp.inventory.service.StockTransService;
import com.viettel.erp.inventory.service.WarehouseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Kiểm thử nghiệp vụ chuyển kho (TRANSFER): chống deadlock khi chuyển ngược chiều,
 * bảo toàn tổng tồn toàn hệ thống, hủy phiếu chuyển và hiển thị trên thẻ kho.
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "oracle.it", matches = "true")
class StockTransferIntegrationTest {

    @Autowired
    private WarehouseService warehouseService;
    @Autowired
    private ProductService productService;
    @Autowired
    private StockTransService stockTransService;
    @Autowired
    private PessimisticStockTransConfirmService confirmService;
    @Autowired
    private StockService stockService;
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

    @BeforeEach
    void setUp() {
        this.stockTransDetailRepository.deleteAll();
        this.stockTransRepository.deleteAll();
        this.stockRepository.deleteAll();
        this.productRepository.deleteAll();
        this.warehouseRepository.deleteAll();
    }

    @Test
    void chuyenKhoNguocChieuDongThoi_khongDeadlock_tongTonKhongDoi() throws Exception {
        createWarehouse("K01");
        createWarehouse("K02");
        long p1 = createProduct("SP001");
        long p2 = createProduct("SP002");

        // Nhập ban đầu cho cả 2 kho
        importAndConfirm("K01", List.of(line("SP001", 100L), line("SP002", 100L)), "IMP-1");
        importAndConfirm("K02", List.of(line("SP001", 100L), line("SP002", 100L)), "IMP-2");

        long totalP1Before = this.stockRepository.sumQuantityByProductId(p1);
        long totalP2Before = this.stockRepository.sumQuantityByProductId(p2);

        List<String> codes = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            // 5 phiếu K01 -> K02 và 5 phiếu ngược lại K02 -> K01 cùng chứa SP001 & SP002
            String src = (i % 2 == 0) ? "K01" : "K02";
            String dst = (i % 2 == 0) ? "K02" : "K01";
            codes.add(this.stockTransService.create(
                    createReq("TRANSFER", src, dst, "TR-" + i,
                            List.of(line("SP001", 5L), line("SP002", 3L)))).getTransCode());
        }

        CountDownLatch ready = new CountDownLatch(codes.size());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(codes.size());
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (String code : codes) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    this.confirmService.confirm(code);
                    return null;
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> f : futures) {
                f.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(this.stockRepository.sumQuantityByProductId(p1)).isEqualTo(totalP1Before);
        assertThat(this.stockRepository.sumQuantityByProductId(p2)).isEqualTo(totalP2Before);
    }

    @Test
    void chuyenKho_theKhoVaHuyPhieu() {
        createWarehouse("K01");
        createWarehouse("K02");
        long p1 = createProduct("SP001");

        importAndConfirm("K01", List.of(line("SP001", 50L)), "IMP-K01");
        String trCode = this.stockTransService.create(
                createReq("TRANSFER", "K01", "K02", "TR-CARD", List.of(line("SP001", 20L)))).getTransCode();
        this.confirmService.confirm(trCode);

        // Kiểm tra thẻ kho nguồn (xuất 20) và kho đích (nhập 20)
        StockCardRequest srcReq = new StockCardRequest();
        srcReq.setWarehouseCode("K01");
        srcReq.setProductCode("SP001");
        srcReq.setFromDate(LocalDate.now().minusDays(1));
        srcReq.setToDate(LocalDate.now());
        StockCardResponse srcCard = this.stockService.getStockCard(srcReq);
        assertThat(srcCard.getClosingBalance()).isEqualTo(30L);
        assertThat(srcCard.getItems().get(1).getExportQuantity()).isEqualTo(20L);
        assertThat(srcCard.getItems().get(1).getImportQuantity()).isEqualTo(0L);

        StockCardRequest dstReq = new StockCardRequest();
        dstReq.setWarehouseCode("K02");
        dstReq.setProductCode("SP001");
        dstReq.setFromDate(LocalDate.now().minusDays(1));
        dstReq.setToDate(LocalDate.now());
        StockCardResponse dstCard = this.stockService.getStockCard(dstReq);
        assertThat(dstCard.getClosingBalance()).isEqualTo(20L);
        assertThat(dstCard.getItems().get(0).getImportQuantity()).isEqualTo(20L);
        assertThat(dstCard.getItems().get(0).getExportQuantity()).isEqualTo(0L);

        // Xuất bớt hàng ở kho đích -> hủy phiếu chuyển phải bị từ chối 422
        String expCode = this.stockTransService.create(
                createReq("EXPORT", "K02", null, "EXP-K02", List.of(line("SP001", 5L)))).getTransCode();
        this.confirmService.confirm(expCode);

        assertThatThrownBy(() -> this.stockTransService.cancel(trCode))
                .isInstanceOfSatisfying(BusinessException.class, ex ->
                        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT));

        // Hủy phiếu xuất -> hủy phiếu chuyển thành công -> tổng tồn không đổi
        this.stockTransService.cancel(expCode);
        this.stockTransService.cancel(trCode);

        assertThat(this.stockRepository.sumQuantityByProductId(p1)).isEqualTo(50L);
    }

    private void createWarehouse(String code) {
        WarehouseCreateRequest req = new WarehouseCreateRequest();
        req.setWarehouseCode(code);
        req.setName("Kho " + code);
        this.warehouseService.create(req);
    }

    private long createProduct(String code) {
        ProductCreateRequest req = new ProductCreateRequest();
        req.setProductCode(code);
        req.setName("SP " + code);
        req.setUnit("Cái");
        return this.productService.create(req).getProductId();
    }

    private void importAndConfirm(String whCode, List<StockTransLineRequest> lines, String code) {
        String created = this.stockTransService.create(createReq("IMPORT", whCode, null, code, lines)).getTransCode();
        this.confirmService.confirm(created);
    }

    private static StockTransCreateRequest createReq(String type, String wh, String toWh, String code,
                                                     List<StockTransLineRequest> lines) {
        StockTransCreateRequest req = new StockTransCreateRequest();
        req.setTransCode(code);
        req.setTransType(type);
        req.setWarehouseCode(wh);
        req.setToWarehouseCode(toWh);
        req.setLines(lines);
        return req;
    }

    private static StockTransLineRequest line(String code, Long qty) {
        StockTransLineRequest l = new StockTransLineRequest();
        l.setProductCode(code);
        l.setQuantity(qty);
        return l;
    }
}

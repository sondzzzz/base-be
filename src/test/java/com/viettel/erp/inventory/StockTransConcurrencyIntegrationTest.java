package com.viettel.erp.inventory;

import com.viettel.erp.inventory.constant.StockTransStatus;
import com.viettel.erp.inventory.dto.ProductCreateRequest;
import com.viettel.erp.inventory.dto.StockTransCreateRequest;
import com.viettel.erp.inventory.dto.StockTransLineRequest;
import com.viettel.erp.inventory.dto.WarehouseCreateRequest;
import com.viettel.erp.inventory.entity.Stock;
import com.viettel.erp.inventory.repository.ProductRepository;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransDetailRepository;
import com.viettel.erp.inventory.repository.StockTransRepository;
import com.viettel.erp.inventory.repository.WarehouseRepository;
import com.viettel.erp.inventory.service.OptimisticStockTransConfirmService;
import com.viettel.erp.inventory.service.PessimisticStockTransConfirmService;
import com.viettel.erp.inventory.service.ProductService;
import com.viettel.erp.inventory.service.StockTransConfirmService;
import com.viettel.erp.inventory.service.StockTransService;
import com.viettel.erp.inventory.service.WarehouseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kiểm thử đồng thời với {@link ExecutorService} cho cả 2 chiến lược Optimistic và Pessimistic Locking.
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "oracle.it", matches = "true")
class StockTransConcurrencyIntegrationTest {

    private static final Logger log = LoggerFactory.getLogger(StockTransConcurrencyIntegrationTest.class);

    @Autowired
    private WarehouseService warehouseService;
    @Autowired
    private ProductService productService;
    @Autowired
    private StockTransService stockTransService;
    @Autowired
    private OptimisticStockTransConfirmService optimisticConfirmService;
    @Autowired
    private PessimisticStockTransConfirmService pessimisticConfirmService;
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
    void haiPhieuXuatCungLuc_ton10Xuat8_chiMotThanhCong_optimistic() throws Exception {
        runTwoConcurrentExports(this.optimisticConfirmService);
    }

    @Test
    void haiPhieuXuatCungLuc_ton10Xuat8_chiMotThanhCong_pessimistic() throws Exception {
        runTwoConcurrentExports(this.pessimisticConfirmService);
    }

    @Test
    void haiMuoiThreadXuatCungLuc_optimistic() throws Exception {
        Result r = runTwentyConcurrentExports(this.optimisticConfirmService, 100L, 8L);
        log.info("CONCURRENCY_BENCHMARK mode=OPTIMISTIC success={} failed={} elapsedMs={} finalStock={}",
                r.successCount(), r.failedCount(), r.elapsedMs(), r.finalStock());

        assertThat(r.finalStock()).isGreaterThanOrEqualTo(0L);
        assertThat(100L - r.successCount() * 8L).isEqualTo(r.finalStock());
        assertThat(r.successCount()).isGreaterThan(0).isLessThanOrEqualTo(12);
    }

    @Test
    void haiMuoiThreadXuatCungLuc_pessimistic() throws Exception {
        Result r = runTwentyConcurrentExports(this.pessimisticConfirmService, 100L, 8L);
        log.info("CONCURRENCY_BENCHMARK mode=PESSIMISTIC success={} failed={} elapsedMs={} finalStock={}",
                r.successCount(), r.failedCount(), r.elapsedMs(), r.finalStock());

        assertThat(r.finalStock()).isGreaterThanOrEqualTo(0L);
        assertThat(100L - r.successCount() * 8L).isEqualTo(r.finalStock());
        assertThat(r.successCount()).isEqualTo(12);
        assertThat(r.finalStock()).isEqualTo(4L);
    }

    private void runTwoConcurrentExports(StockTransConfirmService confirmService) throws Exception {
        long whId = seedStock("K01", "SP001", 10L);
        long prodId = this.productRepository.findByProductCode("SP001").orElseThrow().getProductId();

        String code1 = createExportDraft("K01", "SP001", 8L, "PX-2A");
        String code2 = createExportDraft("K01", "SP001", 8L, "PX-2B");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (String code : List.of(code1, code2)) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await(5, TimeUnit.SECONDS);
                        confirmService.confirm(code);
                        success.incrementAndGet();
                    } catch (Exception ignored) {
                        // Phía thua nhận 409 hoặc 422
                    }
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> f : futures) {
                f.get(15, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        Stock finalStock = this.stockRepository.findByWarehouseIdAndProductId(whId, prodId).orElseThrow();
        assertThat(success.get()).isEqualTo(1);
        assertThat(finalStock.getQuantity()).isEqualTo(2L);
    }

    private Result runTwentyConcurrentExports(StockTransConfirmService confirmService,
                                              long initialQty,
                                              long exportQtyEach) throws Exception {
        long whId = seedStock("K01", "SP001", initialQty);
        long prodId = this.productRepository.findByProductCode("SP001").orElseThrow().getProductId();

        int threads = 20;
        List<String> transCodes = new ArrayList<>(threads);
        for (int i = 1; i <= threads; i++) {
            transCodes.add(createExportDraft("K01", "SP001", exportQtyEach, "PX-20-" + i));
        }

        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        long startNanos;
        try {
            List<Future<?>> futures = new ArrayList<>(threads);
            for (String code : transCodes) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await(10, TimeUnit.SECONDS);
                        confirmService.confirm(code);
                        success.incrementAndGet();
                    } catch (Exception ex) {
                        failed.incrementAndGet();
                    }
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            startNanos = System.nanoTime();
            start.countDown();
            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);

        long confirmedCount = transCodes.stream()
                .map(c -> this.stockTransRepository.findByTransCode(c).orElseThrow().getStatus())
                .filter(StockTransStatus.CONFIRMED::equals)
                .count();
        assertThat(confirmedCount).isEqualTo(success.get());

        long finalQty = this.stockRepository.findByWarehouseIdAndProductId(whId, prodId).orElseThrow().getQuantity();
        return new Result(success.get(), failed.get(), elapsedMs, finalQty);
    }

    private long seedStock(String whCode, String prodCode, long qty) {
        WarehouseCreateRequest wReq = new WarehouseCreateRequest();
        wReq.setWarehouseCode(whCode);
        wReq.setName("Kho " + whCode);
        long whId = this.warehouseService.create(wReq).getWarehouseId();

        ProductCreateRequest pReq = new ProductCreateRequest();
        pReq.setProductCode(prodCode);
        pReq.setName("Sản phẩm " + prodCode);
        pReq.setUnit("Cái");
        this.productService.create(pReq);

        StockTransLineRequest l = new StockTransLineRequest();
        l.setProductCode(prodCode);
        l.setQuantity(qty);
        StockTransCreateRequest imp = new StockTransCreateRequest();
        imp.setTransCode("INIT-" + whCode + "-" + prodCode);
        imp.setTransType("IMPORT");
        imp.setWarehouseCode(whCode);
        imp.setLines(List.of(l));
        String code = this.stockTransService.create(imp).getTransCode();
        this.pessimisticConfirmService.confirm(code);
        return whId;
    }

    private String createExportDraft(String whCode, String prodCode, long qty, String transCode) {
        StockTransLineRequest l = new StockTransLineRequest();
        l.setProductCode(prodCode);
        l.setQuantity(qty);
        StockTransCreateRequest req = new StockTransCreateRequest();
        req.setTransCode(transCode);
        req.setTransType("EXPORT");
        req.setWarehouseCode(whCode);
        req.setLines(List.of(l));
        return this.stockTransService.create(req).getTransCode();
    }

    private record Result(int successCount, int failedCount, long elapsedMs, long finalStock) {
    }
}

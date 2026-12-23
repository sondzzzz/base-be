package com.viettel.erp.inventory;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.inventory.constant.StockTransStatus;
import com.viettel.erp.inventory.dto.InsufficientStockDTO;
import com.viettel.erp.inventory.dto.ProductCreateRequest;
import com.viettel.erp.inventory.dto.StockTransCreateRequest;
import com.viettel.erp.inventory.dto.StockTransLineRequest;
import com.viettel.erp.inventory.dto.StockTransResponse;
import com.viettel.erp.inventory.dto.WarehouseCreateRequest;
import com.viettel.erp.inventory.entity.Stock;
import com.viettel.erp.inventory.repository.ProductRepository;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransDetailRepository;
import com.viettel.erp.inventory.repository.StockTransRepository;
import com.viettel.erp.inventory.repository.WarehouseRepository;
import com.viettel.erp.inventory.service.PessimisticStockTransConfirmService;
import com.viettel.erp.inventory.service.ProductService;
import com.viettel.erp.inventory.service.StockTransConfirmTxExecutor;
import com.viettel.erp.inventory.service.StockTransService;
import com.viettel.erp.inventory.service.WarehouseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;

/**
 * Chứng minh tính nguyên tử của transaction khi xác nhận và hủy phiếu kho.
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "oracle.it", matches = "true")
class StockTransTransactionIntegrationTest {

    @Autowired
    private WarehouseService warehouseService;
    @Autowired
    private ProductService productService;
    @Autowired
    private StockTransService stockTransService;
    @Autowired
    private PessimisticStockTransConfirmService confirmService;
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
    @MockitoSpyBean
    private StockTransConfirmTxExecutor txExecutor;

    @BeforeEach
    void setUp() {
        reset(this.txExecutor);
        this.stockTransDetailRepository.deleteAll();
        this.stockTransRepository.deleteAll();
        this.stockRepository.deleteAll();
        this.productRepository.deleteAll();
        this.warehouseRepository.deleteAll();
    }

    @Test
    void confirm_loiODongThu3_rollbackCaHaiDongDauVaPhieuVanDraft() {
        createWarehouse("K01");
        var p1 = createProduct("SP001");
        var p2 = createProduct("SP002");
        var p3 = createProduct("SP003");

        StockTransResponse draft = this.stockTransService.create(
                createReq("IMPORT", "K01", null, List.of(
                        line("SP001", 10L),
                        line("SP002", 20L),
                        line("SP003", 30L)
                )));

        AtomicInteger counter = new AtomicInteger(0);
        doAnswer(invocation -> {
            if (counter.incrementAndGet() == 3) {
                throw new RuntimeException("Giả lập lỗi ở dòng thứ 3");
            }
            return invocation.callRealMethod();
        }).when(this.txExecutor).adjustStock(any(), anyLong(), anyLong(), anyLong(), any(LocalDateTime.class));

        assertThatThrownBy(() -> this.confirmService.confirm(draft.getTransCode()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("dòng thứ 3");

        // Xác minh 2 dòng đầu đã bị rollback và phiếu vẫn ở DRAFT
        assertThat(this.stockRepository.findByWarehouseIdAndProductId(draft.getWarehouseId(), p1.getProductId())).isEmpty();
        assertThat(this.stockRepository.findByWarehouseIdAndProductId(draft.getWarehouseId(), p2.getProductId())).isEmpty();
        assertThat(this.stockRepository.findByWarehouseIdAndProductId(draft.getWarehouseId(), p3.getProductId())).isEmpty();
        assertThat(this.stockTransRepository.findByTransCode(draft.getTransCode()).orElseThrow().getStatus())
                .isEqualTo(StockTransStatus.DRAFT);
    }

    @Test
    void confirm_phieuDaConfirmed_tuChoiKhongCongTonLanHai() {
        createWarehouse("K01");
        var p1 = createProduct("SP001");

        StockTransResponse draft = this.stockTransService.create(
                createReq("IMPORT", "K01", null, List.of(line("SP001", 50L))));
        this.confirmService.confirm(draft.getTransCode());

        assertThatThrownBy(() -> this.confirmService.confirm(draft.getTransCode()))
                .isInstanceOfSatisfying(BusinessException.class, ex ->
                        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT));

        Stock stock = this.stockRepository.findByWarehouseIdAndProductId(draft.getWarehouseId(), p1.getProductId()).orElseThrow();
        assertThat(stock.getQuantity()).isEqualTo(50L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void confirm_exportThieuHang_tuChoiCaPhieuVaTraDanhSachThieu() {
        createWarehouse("K01");
        var p1 = createProduct("SP001");
        createProduct("SP002");

        StockTransResponse imp = this.stockTransService.create(
                createReq("IMPORT", "K01", null, List.of(line("SP001", 10L), line("SP002", 5L))));
        this.confirmService.confirm(imp.getTransCode());

        StockTransResponse exp = this.stockTransService.create(
                createReq("EXPORT", "K01", null, List.of(line("SP001", 4L), line("SP002", 9L))));

        assertThatThrownBy(() -> this.confirmService.confirm(exp.getTransCode()))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("INSUFFICIENT_STOCK");
                    List<InsufficientStockDTO> missing = (List<InsufficientStockDTO>) ex.getContent();
                    assertThat(missing).hasSize(1);
                    assertThat(missing.get(0).getProductCode()).isEqualTo("SP002");
                    assertThat(missing.get(0).getRequiredQuantity()).isEqualTo(9L);
                    assertThat(missing.get(0).getAvailableQuantity()).isEqualTo(5L);
                });

        // SP001 không bị trừ
        assertThat(this.stockRepository.findByWarehouseIdAndProductId(imp.getWarehouseId(), p1.getProductId())
                .orElseThrow().getQuantity()).isEqualTo(10L);
        assertThat(this.stockTransRepository.findByTransCode(exp.getTransCode()).orElseThrow().getStatus())
                .isEqualTo(StockTransStatus.DRAFT);
    }

    @Test
    void cancel_phieuNhapDaBiXuatDi_tuChoiKhongChoHuy() {
        createWarehouse("K01");
        var p1 = createProduct("SP001");

        StockTransResponse imp = this.stockTransService.create(
                createReq("IMPORT", "K01", null, List.of(line("SP001", 10L))));
        this.confirmService.confirm(imp.getTransCode());

        StockTransResponse exp = this.stockTransService.create(
                createReq("EXPORT", "K01", null, List.of(line("SP001", 6L))));
        this.confirmService.confirm(exp.getTransCode());

        // Hủy phiếu nhập 10 khi chỉ còn 4 -> phải từ chối 422
        assertThatThrownBy(() -> this.stockTransService.cancel(imp.getTransCode()))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("CANNOT_CANCEL_INSUFFICIENT_STOCK");
                });

        assertThat(this.stockRepository.findByWarehouseIdAndProductId(imp.getWarehouseId(), p1.getProductId())
                .orElseThrow().getQuantity()).isEqualTo(4L);
        assertThat(this.stockTransRepository.findByTransCode(imp.getTransCode()).orElseThrow().getStatus())
                .isEqualTo(StockTransStatus.CONFIRMED);

        // Hủy phiếu xuất trước -> tồn về 10 -> sau đó hủy phiếu nhập thành công -> tồn về 0
        this.stockTransService.cancel(exp.getTransCode());
        assertThat(this.stockRepository.findByWarehouseIdAndProductId(imp.getWarehouseId(), p1.getProductId())
                .orElseThrow().getQuantity()).isEqualTo(10L);

        this.stockTransService.cancel(imp.getTransCode());
        assertThat(this.stockRepository.findByWarehouseIdAndProductId(imp.getWarehouseId(), p1.getProductId())
                .orElseThrow().getQuantity()).isEqualTo(0L);
        assertThat(this.stockTransRepository.findByTransCode(imp.getTransCode()).orElseThrow().getStatus())
                .isEqualTo(StockTransStatus.CANCELLED);
    }

    private void createWarehouse(String code) {
        WarehouseCreateRequest req = new WarehouseCreateRequest();
        req.setWarehouseCode(code);
        req.setName("Kho " + code);
        this.warehouseService.create(req);
    }

    private com.viettel.erp.inventory.dto.ProductResponse createProduct(String code) {
        ProductCreateRequest req = new ProductCreateRequest();
        req.setProductCode(code);
        req.setName("Sản phẩm " + code);
        req.setUnit("Cái");
        return this.productService.create(req);
    }

    private static StockTransCreateRequest createReq(String type, String wh, String toWh,
                                                     List<StockTransLineRequest> lines) {
        StockTransCreateRequest req = new StockTransCreateRequest();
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

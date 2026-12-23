package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.inventory.constant.MasterStatus;
import com.viettel.erp.inventory.constant.StockTransStatus;
import com.viettel.erp.inventory.dto.StockCardRequest;
import com.viettel.erp.inventory.dto.StockTransCreateRequest;
import com.viettel.erp.inventory.dto.StockTransLineRequest;
import com.viettel.erp.inventory.dto.StockTransSearchRequest;
import com.viettel.erp.inventory.dto.StockTransUpdateRequest;
import com.viettel.erp.inventory.entity.Product;
import com.viettel.erp.inventory.entity.StockTrans;
import com.viettel.erp.inventory.entity.Warehouse;
import com.viettel.erp.inventory.repository.ProductRepository;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransDetailRepository;
import com.viettel.erp.inventory.repository.StockTransRepository;
import com.viettel.erp.inventory.repository.WarehouseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockTransServiceTest {

    @Mock
    private StockTransRepository stockTransRepository;
    @Mock
    private StockTransDetailRepository stockTransDetailRepository;
    @Mock
    private StockRepository stockRepository;
    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private StockTransConfirmTxExecutor txExecutor;
    @InjectMocks
    private StockTransService stockTransService;

    @Mock
    private WarehouseService warehouseService;
    @Mock
    private ProductService productService;

    @Test
    void create_khoInactive_tra422() {
        Warehouse inactiveWh = warehouse(1L, "K01", MasterStatus.INACTIVE);
        when(this.warehouseRepository.findByWarehouseCode("K01")).thenReturn(Optional.of(inactiveWh));

        StockTransCreateRequest req = createReq("IMPORT", "K01", null, List.of(line("SP001", 5L)));

        assertThatThrownBy(() -> this.stockTransService.create(req))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("WAREHOUSE_INACTIVE");
                });
    }

    @Test
    void create_sanPhamInactive_tra422() {
        when(this.warehouseRepository.findByWarehouseCode("K01"))
                .thenReturn(Optional.of(warehouse(1L, "K01", MasterStatus.ACTIVE)));
        when(this.productRepository.findByProductCodeIn(any()))
                .thenReturn(List.of(product(10L, "SP001", MasterStatus.INACTIVE)));

        StockTransCreateRequest req = createReq("IMPORT", "K01", null, List.of(line("SP001", 5L)));

        assertThatThrownBy(() -> this.stockTransService.create(req))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("PRODUCT_INACTIVE");
                });
    }

    @Test
    void create_trungSanPhamTrongPhieu_tra400() {
        when(this.warehouseRepository.findByWarehouseCode("K01"))
                .thenReturn(Optional.of(warehouse(1L, "K01", MasterStatus.ACTIVE)));

        StockTransCreateRequest req = createReq("IMPORT", "K01", null,
                List.of(line("SP001", 5L), line("sp001", 3L)));

        assertThatThrownBy(() -> this.stockTransService.create(req))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getErrorCode()).isEqualTo("DUPLICATE_PRODUCT_IN_TRANS");
                });
    }

    @Test
    void create_transferTrungKhoNguonVaDich_tra422() {
        when(this.warehouseRepository.findByWarehouseCode("K01"))
                .thenReturn(Optional.of(warehouse(1L, "K01", MasterStatus.ACTIVE)));

        StockTransCreateRequest req = createReq("TRANSFER", "K01", "K01", List.of(line("SP001", 5L)));

        assertThatThrownBy(() -> this.stockTransService.create(req))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("SAME_WAREHOUSE_TRANSFER");
                });
    }

    @Test
    void update_phieuKhongConDraft_tra422() {
        StockTrans confirmed = new StockTrans();
        confirmed.setTransCode("PN-001");
        confirmed.setStatus(StockTransStatus.CONFIRMED);
        when(this.stockTransRepository.findByTransCodeForUpdate("PN-001")).thenReturn(Optional.of(confirmed));

        StockTransUpdateRequest req = new StockTransUpdateRequest();
        req.setTransType("IMPORT");
        req.setWarehouseCode("K01");
        req.setLines(List.of(line("SP001", 5L)));

        assertThatThrownBy(() -> this.stockTransService.update("PN-001", req))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("INVALID_STOCK_TRANS_STATUS");
                });
    }

    @Test
    void search_khoangNgayQua31Ngay_tra400() {
        StockTransSearchRequest req = new StockTransSearchRequest();
        req.setFromDate(LocalDate.now().minusDays(40));
        req.setToDate(LocalDate.now());

        assertThatThrownBy(() -> this.stockTransService.search(req))
                .isInstanceOfSatisfying(BusinessException.class, ex ->
                        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void search_toDateLonHonHomNay_tra400() {
        StockTransSearchRequest req = new StockTransSearchRequest();
        req.setFromDate(LocalDate.now());
        req.setToDate(LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> this.stockTransService.search(req))
                .isInstanceOfSatisfying(BusinessException.class, ex ->
                        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void stockCard_khoangNgayQua3Thang_tra400() {
        StockService stockService = new StockService(this.stockRepository, this.warehouseService, this.productService);
        StockCardRequest req = new StockCardRequest();
        req.setWarehouseCode("K01");
        req.setProductCode("SP001");
        req.setFromDate(LocalDate.now().minusMonths(4));
        req.setToDate(LocalDate.now());

        assertThatThrownBy(() -> stockService.getStockCard(req))
                .isInstanceOfSatisfying(BusinessException.class, ex ->
                        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private static <T> T any() {
        return org.mockito.ArgumentMatchers.any();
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

    private static Warehouse warehouse(Long id, String code, String status) {
        Warehouse w = new Warehouse();
        w.setWarehouseId(id);
        w.setWarehouseCode(code);
        w.setName("Kho " + code);
        w.setStatus(status);
        return w;
    }

    private static Product product(Long id, String code, String status) {
        Product p = new Product();
        p.setProductId(id);
        p.setProductCode(code);
        p.setName("SP " + code);
        p.setUnit("Cái");
        p.setStatus(status);
        return p;
    }
}

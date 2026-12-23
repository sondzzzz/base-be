package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.inventory.constant.MasterStatus;
import com.viettel.erp.inventory.dto.WarehouseCreateRequest;
import com.viettel.erp.inventory.dto.WarehouseResponse;
import com.viettel.erp.inventory.dto.WarehouseUpdateRequest;
import com.viettel.erp.inventory.entity.Warehouse;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransRepository;
import com.viettel.erp.inventory.repository.WarehouseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WarehouseServiceTest {

    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private StockRepository stockRepository;
    @Mock
    private StockTransRepository stockTransRepository;
    @InjectMocks
    private WarehouseService warehouseService;

    @Test
    void create_thanhCong_chuanHoaMaVaGanActive() {
        WarehouseCreateRequest req = new WarehouseCreateRequest();
        req.setWarehouseCode(" k01 ");
        req.setName(" Kho Hà Nội ");
        req.setAddress(" Hà Nội ");

        when(this.warehouseRepository.existsByWarehouseCode("K01")).thenReturn(false);
        when(this.warehouseRepository.saveAndFlush(any(Warehouse.class))).thenAnswer(inv -> {
            Warehouse w = inv.getArgument(0);
            w.setWarehouseId(1L);
            w.setVersion(0L);
            return w;
        });

        WarehouseResponse res = this.warehouseService.create(req);

        assertThat(res.getWarehouseCode()).isEqualTo("K01");
        assertThat(res.getName()).isEqualTo("Kho Hà Nội");
        assertThat(res.getStatus()).isEqualTo(MasterStatus.ACTIVE);
    }

    @Test
    void create_trungMa_tra409() {
        WarehouseCreateRequest req = new WarehouseCreateRequest();
        req.setWarehouseCode("K01");
        req.setName("Kho 1");
        when(this.warehouseRepository.existsByWarehouseCode("K01")).thenReturn(true);

        assertThatThrownBy(() -> this.warehouseService.create(req))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("WAREHOUSE_CODE_EXISTS");
                });
        verify(this.warehouseRepository, never()).saveAndFlush(any());
    }

    @Test
    void update_xungDotVersion_tra409() {
        Warehouse existing = warehouse(1L, "K01", MasterStatus.ACTIVE, 2L);
        when(this.warehouseRepository.findByWarehouseCode("K01")).thenReturn(Optional.of(existing));

        WarehouseUpdateRequest req = new WarehouseUpdateRequest();
        req.setName("Tên mới");
        req.setVersion(1L);

        assertThatThrownBy(() -> this.warehouseService.update("K01", req))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("WAREHOUSE_VERSION_CONFLICT");
                });
        verify(this.warehouseRepository, never()).saveAndFlush(any());
    }

    @Test
    void softDelete_conTonKho_tra422() {
        Warehouse existing = warehouse(1L, "K01", MasterStatus.ACTIVE, 0L);
        when(this.warehouseRepository.findByWarehouseCode("K01")).thenReturn(Optional.of(existing));
        when(this.stockRepository.existsByWarehouseIdAndQuantityGreaterThan(1L, 0L)).thenReturn(true);

        assertThatThrownBy(() -> this.warehouseService.softDelete("K01"))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("WAREHOUSE_HAS_STOCK");
                });
        verify(this.warehouseRepository, never()).saveAndFlush(any());
    }

    @Test
    void softDelete_conPhieuDraft_tra422() {
        Warehouse existing = warehouse(1L, "K01", MasterStatus.ACTIVE, 0L);
        when(this.warehouseRepository.findByWarehouseCode("K01")).thenReturn(Optional.of(existing));
        when(this.stockRepository.existsByWarehouseIdAndQuantityGreaterThan(1L, 0L)).thenReturn(false);
        when(this.stockTransRepository.existsDraftByWarehouseId(1L)).thenReturn(true);

        assertThatThrownBy(() -> this.warehouseService.softDelete("K01"))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("WAREHOUSE_HAS_DRAFT_TRANS");
                });
        verify(this.warehouseRepository, never()).saveAndFlush(any());
    }

    @Test
    void softDelete_khongConTonVaDraft_chuyenInactive() {
        Warehouse existing = warehouse(1L, "K01", MasterStatus.ACTIVE, 0L);
        when(this.warehouseRepository.findByWarehouseCode("K01")).thenReturn(Optional.of(existing));
        when(this.stockRepository.existsByWarehouseIdAndQuantityGreaterThan(1L, 0L)).thenReturn(false);
        when(this.stockTransRepository.existsDraftByWarehouseId(1L)).thenReturn(false);

        this.warehouseService.softDelete("K01");

        assertThat(existing.getStatus()).isEqualTo(MasterStatus.INACTIVE);
        verify(this.warehouseRepository).saveAndFlush(existing);
    }

    private static Warehouse warehouse(Long id, String code, String status, Long version) {
        Warehouse w = new Warehouse();
        w.setWarehouseId(id);
        w.setWarehouseCode(code);
        w.setName("Kho " + code);
        w.setStatus(status);
        w.setVersion(version);
        return w;
    }
}

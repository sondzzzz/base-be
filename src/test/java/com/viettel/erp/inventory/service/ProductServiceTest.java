package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.inventory.constant.MasterStatus;
import com.viettel.erp.inventory.dto.ProductCreateRequest;
import com.viettel.erp.inventory.dto.ProductResponse;
import com.viettel.erp.inventory.dto.ProductUpdateRequest;
import com.viettel.erp.inventory.entity.Product;
import com.viettel.erp.inventory.repository.ProductRepository;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransDetailRepository;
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
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private StockRepository stockRepository;
    @Mock
    private StockTransDetailRepository stockTransDetailRepository;
    @InjectMocks
    private ProductService productService;

    @Test
    void create_thanhCong_chuanHoaMaVaGanActive() {
        ProductCreateRequest req = new ProductCreateRequest();
        req.setProductCode(" sp001 ");
        req.setName(" Sản phẩm 1 ");
        req.setUnit(" Cái ");

        when(this.productRepository.existsByProductCode("SP001")).thenReturn(false);
        when(this.productRepository.saveAndFlush(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setProductId(10L);
            p.setVersion(0L);
            return p;
        });

        ProductResponse res = this.productService.create(req);

        assertThat(res.getProductCode()).isEqualTo("SP001");
        assertThat(res.getUnit()).isEqualTo("Cái");
        assertThat(res.getStatus()).isEqualTo(MasterStatus.ACTIVE);
    }

    @Test
    void create_trungMa_tra409() {
        ProductCreateRequest req = new ProductCreateRequest();
        req.setProductCode("SP001");
        req.setName("SP 1");
        req.setUnit("Cái");
        when(this.productRepository.existsByProductCode("SP001")).thenReturn(true);

        assertThatThrownBy(() -> this.productService.create(req))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("PRODUCT_CODE_EXISTS");
                });
        verify(this.productRepository, never()).saveAndFlush(any());
    }

    @Test
    void update_xungDotVersion_tra409() {
        Product existing = product(10L, "SP001", MasterStatus.ACTIVE, 3L);
        when(this.productRepository.findByProductCode("SP001")).thenReturn(Optional.of(existing));

        ProductUpdateRequest req = new ProductUpdateRequest();
        req.setName("Tên mới");
        req.setUnit("Hộp");
        req.setVersion(2L);

        assertThatThrownBy(() -> this.productService.update("SP001", req))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("PRODUCT_VERSION_CONFLICT");
                });
        verify(this.productRepository, never()).saveAndFlush(any());
    }

    @Test
    void softDelete_conTonKho_tra422() {
        Product existing = product(10L, "SP001", MasterStatus.ACTIVE, 0L);
        when(this.productRepository.findByProductCode("SP001")).thenReturn(Optional.of(existing));
        when(this.stockRepository.existsByProductIdAndQuantityGreaterThan(10L, 0L)).thenReturn(true);

        assertThatThrownBy(() -> this.productService.softDelete("SP001"))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("PRODUCT_HAS_STOCK");
                });
    }

    @Test
    void softDelete_conPhieuDraft_tra422() {
        Product existing = product(10L, "SP001", MasterStatus.ACTIVE, 0L);
        when(this.productRepository.findByProductCode("SP001")).thenReturn(Optional.of(existing));
        when(this.stockRepository.existsByProductIdAndQuantityGreaterThan(10L, 0L)).thenReturn(false);
        when(this.stockTransDetailRepository.existsDraftByProductId(10L)).thenReturn(true);

        assertThatThrownBy(() -> this.productService.softDelete("SP001"))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(ex.getErrorCode()).isEqualTo("PRODUCT_HAS_DRAFT_TRANS");
                });
    }

    @Test
    void softDelete_hopLe_chuyenInactive() {
        Product existing = product(10L, "SP001", MasterStatus.ACTIVE, 0L);
        when(this.productRepository.findByProductCode("SP001")).thenReturn(Optional.of(existing));
        when(this.stockRepository.existsByProductIdAndQuantityGreaterThan(10L, 0L)).thenReturn(false);
        when(this.stockTransDetailRepository.existsDraftByProductId(10L)).thenReturn(false);

        this.productService.softDelete("SP001");

        assertThat(existing.getStatus()).isEqualTo(MasterStatus.INACTIVE);
        verify(this.productRepository).saveAndFlush(existing);
    }

    private static Product product(Long id, String code, String status, Long version) {
        Product p = new Product();
        p.setProductId(id);
        p.setProductCode(code);
        p.setName("Sản phẩm " + code);
        p.setUnit("Cái");
        p.setStatus(status);
        p.setVersion(version);
        return p;
    }
}

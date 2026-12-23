package com.viettel.erp.example.service;

import com.viettel.erp.common.context.UserContext;
import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.example.constant.ExampleItemStatus;
import com.viettel.erp.example.dto.ExampleItemCreateRequest;
import com.viettel.erp.example.dto.ExampleItemResponse;
import com.viettel.erp.example.dto.ExampleItemUpdateRequest;
import com.viettel.erp.example.entity.ExampleItem;
import com.viettel.erp.example.repository.ExampleItemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Test đơn vị cho service: repository và UserContext được giả lập (mock), không cần database.
 */
@ExtendWith(MockitoExtension.class)
class ExampleItemServiceTest {

    @Mock
    private ExampleItemRepository exampleItemRepository;
    @Mock
    private UserContext userContext;
    @InjectMocks
    private ExampleItemService exampleItemService;

    @Test
    void create_chuanHoaMa_ganTrangThaiMacDinhVaNguoiTao() {
        ExampleItemCreateRequest request = new ExampleItemCreateRequest();
        request.setItemCode(" item-009 ");
        request.setItemName(" Mặt hàng 9 ");
        request.setPrice(new BigDecimal("1000"));
        when(this.exampleItemRepository.existsByItemCode("ITEM-009")).thenReturn(false);
        when(this.userContext.requireUsername()).thenReturn("intern01");
        when(this.exampleItemRepository.save(any(ExampleItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ExampleItemResponse response = this.exampleItemService.create(request);

        ArgumentCaptor<ExampleItem> saved = ArgumentCaptor.forClass(ExampleItem.class);
        verify(this.exampleItemRepository).save(saved.capture());
        assertThat(saved.getValue().getItemCode()).isEqualTo("ITEM-009");
        assertThat(saved.getValue().getItemName()).isEqualTo("Mặt hàng 9");
        assertThat(saved.getValue().getStatus()).isEqualTo(ExampleItemStatus.ACTIVE);
        assertThat(saved.getValue().getCreatedUser()).isEqualTo("intern01");
        assertThat(saved.getValue().getCreatedDate()).isNotNull();
        assertThat(response.getItemCode()).isEqualTo("ITEM-009");
    }

    @Test
    void create_maDaTonTai_nemLoiVaKhongLuu() {
        ExampleItemCreateRequest request = new ExampleItemCreateRequest();
        request.setItemCode("ITEM-001");
        request.setItemName("Trùng mã");
        request.setPrice(BigDecimal.ONE);
        when(this.exampleItemRepository.existsByItemCode("ITEM-001")).thenReturn(true);

        assertThatThrownBy(() -> this.exampleItemService.create(request))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo("EXAMPLE_ITEM_CODE_EXISTS");
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
        verify(this.exampleItemRepository, never()).save(any());
    }

    @Test
    void update_khongTimThay_nemLoi404() {
        when(this.exampleItemRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.exampleItemService.update(99L, new ExampleItemUpdateRequest()))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo("EXAMPLE_ITEM_NOT_FOUND");
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                });
    }

    @Test
    void update_khongGuiTrangThai_giuNguyenTrangThaiCu() {
        ExampleItem existing = new ExampleItem();
        existing.setItemId(1L);
        existing.setItemCode("ITEM-001");
        existing.setStatus(ExampleItemStatus.INACTIVE);
        ExampleItemUpdateRequest request = new ExampleItemUpdateRequest();
        request.setItemName("Tên mới");
        request.setPrice(new BigDecimal("2500"));
        when(this.exampleItemRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(this.userContext.requireUsername()).thenReturn("intern01");
        when(this.exampleItemRepository.save(existing)).thenReturn(existing);

        ExampleItemResponse response = this.exampleItemService.update(1L, request);

        assertThat(response.getItemName()).isEqualTo("Tên mới");
        assertThat(response.getPrice()).isEqualByComparingTo("2500");
        assertThat(response.getStatus()).isEqualTo(ExampleItemStatus.INACTIVE);
        assertThat(response.getUpdatedUser()).isEqualTo("intern01");
        assertThat(response.getUpdatedDate()).isNotNull();
    }
}

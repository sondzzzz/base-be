package com.viettel.erp.example.service;

import com.viettel.erp.common.context.UserContext;
import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.example.constant.ExampleItemStatus;
import com.viettel.erp.example.dto.ExampleItemResponse;
import com.viettel.erp.example.dto.ExampleItemCreateRequest;
import com.viettel.erp.example.dto.ExampleItemSearchRequest;
import com.viettel.erp.example.dto.ExampleItemStatDTO;
import com.viettel.erp.example.dto.ExampleItemUpdateRequest;
import com.viettel.erp.example.entity.ExampleItem;
import com.viettel.erp.example.repository.ExampleItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Nghiệp vụ mặt hàng mẫu. Mọi kiểm tra nghiệp vụ và transaction nằm ở tầng này;
 * controller chỉ nhận / trả dữ liệu, repository chỉ đọc ghi database.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExampleItemService {

    private final ExampleItemRepository exampleItemRepository;
    private final UserContext userContext;

    @Transactional(readOnly = true)
    public ExampleItemResponse getById(Long itemId) {
        return ExampleItemResponse.from(this.findOrThrow(itemId));
    }

    @Transactional(readOnly = true)
    public PageResponse<ExampleItemResponse> search(ExampleItemSearchRequest request) {
        return this.exampleItemRepository.search(request).map(ExampleItemResponse::from);
    }

    @Transactional(readOnly = true)
    public List<ExampleItemStatDTO> statByStatus(Integer status) {
        return this.exampleItemRepository.statByStatus(status);
    }

    @Transactional
    public ExampleItemResponse create(ExampleItemCreateRequest request) {
        String itemCode = request.getItemCode().trim().toUpperCase();
        if (this.exampleItemRepository.existsByItemCode(itemCode)) {
            throw new BusinessException("EXAMPLE_ITEM_CODE_EXISTS", "Mã mặt hàng " + itemCode + " đã tồn tại");
        }

        ExampleItem item = new ExampleItem();
        item.setItemCode(itemCode);
        item.setItemName(request.getItemName().trim());
        item.setPrice(request.getPrice());
        item.setStatus(request.getStatus() != null ? request.getStatus() : ExampleItemStatus.ACTIVE);
        item.setCreatedUser(this.userContext.requireUsername());
        item.setCreatedDate(LocalDateTime.now());

        ExampleItem saved = this.exampleItemRepository.save(item);
        log.info("Thêm mặt hàng itemId={} itemCode={}", saved.getItemId(), saved.getItemCode());
        return ExampleItemResponse.from(saved);
    }

    @Transactional
    public ExampleItemResponse update(Long itemId, ExampleItemUpdateRequest request) {
        ExampleItem item = this.findOrThrow(itemId);
        item.setItemName(request.getItemName().trim());
        item.setPrice(request.getPrice());
        if (request.getStatus() != null) {
            item.setStatus(request.getStatus());
        }
        item.setUpdatedUser(this.userContext.requireUsername());
        item.setUpdatedDate(LocalDateTime.now());

        ExampleItem saved = this.exampleItemRepository.save(item);
        log.info("Sửa mặt hàng itemId={}", saved.getItemId());
        return ExampleItemResponse.from(saved);
    }

    @Transactional
    public void delete(Long itemId) {
        String username = this.userContext.requireUsername();
        ExampleItem item = this.findOrThrow(itemId);
        this.exampleItemRepository.delete(item);
        log.info("Xoá mặt hàng itemId={} bởi {}", itemId, username);
    }

    private ExampleItem findOrThrow(Long itemId) {
        return this.exampleItemRepository.findById(itemId)
                .orElseThrow(() -> new BusinessException("EXAMPLE_ITEM_NOT_FOUND",
                        "Không tìm thấy mặt hàng có id " + itemId, HttpStatus.NOT_FOUND));
    }
}

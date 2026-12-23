package com.viettel.erp.example.repository;

import com.viettel.erp.example.entity.ExampleItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Truy vấn đơn giản trên một bảng: dùng hàm có sẵn của {@link JpaRepository} ({@code findById}, {@code save},
 * {@code delete}...) hoặc khai báo hàm theo quy tắc đặt tên của Spring Data như {@link #existsByItemCode(String)}.
 * Truy vấn động / gọi thủ tục nằm ở {@link ExampleItemCustomRepository}.
 */
@Repository
public interface ExampleItemRepository extends JpaRepository<ExampleItem, Long>, ExampleItemCustomRepository {

    boolean existsByItemCode(String itemCode);
}

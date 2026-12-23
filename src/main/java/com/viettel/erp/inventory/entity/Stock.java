package com.viettel.erp.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Bảng {@code STOCK} - tồn kho hiện tại theo cặp (WAREHOUSE_ID, PRODUCT_ID).
 * Ràng buộc {@code CHECK (QUANTITY >= 0)} trên DB là lớp chặn cuối cùng.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "STOCK")
public class Stock {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stockSeq")
    @SequenceGenerator(name = "stockSeq", sequenceName = "STOCK_SEQ", allocationSize = 1)
    @Column(name = "STOCK_ID")
    private Long stockId;

    /** FK mềm -> WAREHOUSE.WAREHOUSE_ID. */
    @Column(name = "WAREHOUSE_ID", nullable = false)
    private Long warehouseId;

    /** FK mềm -> PRODUCT.PRODUCT_ID. */
    @Column(name = "PRODUCT_ID", nullable = false)
    private Long productId;

    @Column(name = "QUANTITY", nullable = false)
    private Long quantity;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Long version;

    @Column(name = "UPDATED_DATE", nullable = false)
    private LocalDateTime updatedDate;
}

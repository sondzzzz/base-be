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
 * Bảng {@code STOCK_TRANS} - phiếu nhập, xuất và chuyển kho.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "STOCK_TRANS")
public class StockTrans {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stockTransSeq")
    @SequenceGenerator(name = "stockTransSeq", sequenceName = "STOCK_TRANS_SEQ", allocationSize = 1)
    @Column(name = "TRANS_ID")
    private Long transId;

    @Column(name = "TRANS_CODE", nullable = false, updatable = false, length = 50)
    private String transCode;

    @Column(name = "TRANS_TYPE", nullable = false, length = 20)
    private String transType;

    /** FK mềm -> WAREHOUSE.WAREHOUSE_ID (kho nguồn với TRANSFER). */
    @Column(name = "WAREHOUSE_ID", nullable = false)
    private Long warehouseId;

    /** FK mềm -> WAREHOUSE.WAREHOUSE_ID (kho đích, chỉ dùng cho TRANSFER). */
    @Column(name = "TO_WAREHOUSE_ID")
    private Long toWarehouseId;

    @Column(name = "STATUS", nullable = false, length = 20)
    private String status;

    @Column(name = "NOTE", length = 500)
    private String note;

    @Column(name = "CREATED_DATE", nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @Column(name = "CONFIRMED_DATE")
    private LocalDateTime confirmedDate;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Long version;
}

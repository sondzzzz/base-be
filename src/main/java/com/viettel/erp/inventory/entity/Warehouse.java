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
 * Bảng {@code WAREHOUSE} - danh mục kho hàng.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "WAREHOUSE")
public class Warehouse {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "warehouseSeq")
    @SequenceGenerator(name = "warehouseSeq", sequenceName = "WAREHOUSE_SEQ", allocationSize = 1)
    @Column(name = "WAREHOUSE_ID")
    private Long warehouseId;

    @Column(name = "WAREHOUSE_CODE", nullable = false, updatable = false, length = 50)
    private String warehouseCode;

    @Column(name = "NAME", nullable = false, length = 200)
    private String name;

    @Column(name = "ADDRESS", length = 500)
    private String address;

    @Column(name = "STATUS", nullable = false, length = 20)
    private String status;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Long version;

    @Column(name = "CREATED_DATE", nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @Column(name = "UPDATED_DATE")
    private LocalDateTime updatedDate;
}

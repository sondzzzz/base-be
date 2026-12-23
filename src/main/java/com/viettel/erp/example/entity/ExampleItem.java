package com.viettel.erp.example.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Bảng {@code EXAMPLE_ITEM} (script tạo bảng: {@code scripts/db/14122026_1_example_item.sql}).
 * Cột database viết {@code UPPER_SNAKE}, field Java viết camelCase.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "EXAMPLE_ITEM")
public class ExampleItem {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "exampleItemSeq")
    @SequenceGenerator(name = "exampleItemSeq", sequenceName = "EXAMPLE_ITEM_SEQ", allocationSize = 1)
    @Column(name = "ITEM_ID")
    private Long itemId;

    @Column(name = "ITEM_CODE", nullable = false, updatable = false)
    private String itemCode;

    @Column(name = "ITEM_NAME", nullable = false)
    private String itemName;

    @Column(name = "PRICE", nullable = false)
    private BigDecimal price;

    /** Xem {@code ExampleItemStatus}. */
    @Column(name = "STATUS", nullable = false)
    private Integer status;

    @Column(name = "CREATED_USER", updatable = false)
    private String createdUser;

    @Column(name = "CREATED_DATE", updatable = false)
    private LocalDateTime createdDate;

    @Column(name = "UPDATED_USER")
    private String updatedUser;

    @Column(name = "UPDATED_DATE")
    private LocalDateTime updatedDate;
}

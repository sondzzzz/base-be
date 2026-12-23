package com.viettel.erp.inventory.entity;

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

/**
 * Bảng {@code STOCK_TRANS_DETAIL} - dòng chi tiết sản phẩm trong phiếu kho.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "STOCK_TRANS_DETAIL")
public class StockTransDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stockTransDetailSeq")
    @SequenceGenerator(name = "stockTransDetailSeq", sequenceName = "STOCK_TRANS_DETAIL_SEQ", allocationSize = 1)
    @Column(name = "DETAIL_ID")
    private Long detailId;

    /** FK mềm -> STOCK_TRANS.TRANS_ID. */
    @Column(name = "TRANS_ID", nullable = false)
    private Long transId;

    /** FK mềm -> PRODUCT.PRODUCT_ID. */
    @Column(name = "PRODUCT_ID", nullable = false)
    private Long productId;

    @Column(name = "QUANTITY", nullable = false)
    private Long quantity;
}

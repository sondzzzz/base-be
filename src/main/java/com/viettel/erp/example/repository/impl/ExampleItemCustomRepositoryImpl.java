package com.viettel.erp.example.repository.impl;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.common.util.DBUtils;
import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.example.dto.ExampleItemSearchRequest;
import com.viettel.erp.example.dto.ExampleItemStatDTO;
import com.viettel.erp.example.entity.ExampleItem;
import com.viettel.erp.example.repository.ExampleItemCustomRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import oracle.jdbc.OracleTypes;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Repository
@RequiredArgsConstructor
public class ExampleItemCustomRepositoryImpl implements ExampleItemCustomRepository {

    private static final String PROC_STAT_BY_STATUS = "EXAMPLE_ITEM_STAT_BY_STATUS";

    private final DataSource dataSource;

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Cách 1 - SQL động bằng {@code EntityManager}: điều kiện nào có giá trị mới nối vào câu lệnh.
     * Giá trị luôn truyền qua tham số ({@code :keyword}), không cộng chuỗi vào SQL (tránh SQL injection).
     */
    @Override
    @SuppressWarnings("unchecked")
    public PageResponse<ExampleItem> search(ExampleItemSearchRequest request) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        Map<String, Object> params = new HashMap<>();
        if (StringUtils.isNotBlank(request.getKeyword())) {
            where.append(" AND (UPPER(ITEM_CODE) LIKE :keyword OR UPPER(ITEM_NAME) LIKE :keyword)");
            params.put("keyword", "%" + request.getKeyword().trim().toUpperCase() + "%");
        }
        if (request.getStatus() != null) {
            where.append(" AND STATUS = :status");
            params.put("status", request.getStatus());
        }

        Query countQuery = this.entityManager.createNativeQuery("SELECT COUNT(*) FROM EXAMPLE_ITEM" + where);
        params.forEach(countQuery::setParameter);
        long total = ((Number) countQuery.getSingleResult()).longValue();
        if (total == 0) {
            return new PageResponse<>(List.of(), request.getPage(), request.getSize(), 0);
        }

        Query dataQuery = this.entityManager.createNativeQuery(
                "SELECT * FROM EXAMPLE_ITEM" + where + " ORDER BY ITEM_ID DESC", ExampleItem.class);
        params.forEach(dataQuery::setParameter);
        dataQuery.setFirstResult(request.getPage() * request.getSize());
        dataQuery.setMaxResults(request.getSize());

        return new PageResponse<>(dataQuery.getResultList(), request.getPage(), request.getSize(), total);
    }

    /**
     * Cách 2 - gọi thủ tục Oracle bằng JDBC, đọc kết quả từ tham số OUT kiểu REF CURSOR.
     * Lấy connection qua {@link DataSourceUtils} để dùng chung transaction với JPA (nếu đang có transaction);
     * statement và result set đóng bằng try-with-resources, connection trả lại ở {@code finally}.
     */
    @Override
    public List<ExampleItemStatDTO> statByStatus(Integer status) {
        List<ExampleItemStatDTO> result = new ArrayList<>();
        Connection connection = DataSourceUtils.getConnection(this.dataSource);
        try (CallableStatement cs = connection.prepareCall(DBUtils.prepareCallStored(PROC_STAT_BY_STATUS, 2))) {
            DBUtils.setIntOrNull(cs, 1, status);
            cs.registerOutParameter(2, OracleTypes.REF_CURSOR);
            cs.execute();
            try (ResultSet rs = (ResultSet) cs.getObject(2)) {
                while (rs.next()) {
                    result.add(DBUtils.passDBDataToObject(new ExampleItemStatDTO(), rs, ExampleItemStatDTO.class));
                }
            }
        } catch (SQLException ex) {
            log.error("Gọi thủ tục {} lỗi", PROC_STAT_BY_STATUS, ex);
            throw new BusinessException("DB_ERROR", "Lỗi khi thống kê mặt hàng theo trạng thái",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        } finally {
            DataSourceUtils.releaseConnection(connection, this.dataSource);
        }
        return result;
    }
}

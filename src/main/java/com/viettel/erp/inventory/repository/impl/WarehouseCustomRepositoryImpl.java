package com.viettel.erp.inventory.repository.impl;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.dto.WarehouseSearchRequest;
import com.viettel.erp.inventory.entity.Warehouse;
import com.viettel.erp.inventory.repository.WarehouseCustomRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class WarehouseCustomRepositoryImpl implements WarehouseCustomRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @SuppressWarnings("unchecked")
    public PageResponse<Warehouse> search(WarehouseSearchRequest request) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        Map<String, Object> params = new HashMap<>();
        if (StringUtils.isNotBlank(request.getName())) {
            where.append(" AND UPPER(NAME) LIKE :name");
            params.put("name", "%" + request.getName().trim().toUpperCase() + "%");
        }
        if (StringUtils.isNotBlank(request.getStatus())) {
            where.append(" AND STATUS = :status");
            params.put("status", request.getStatus().trim().toUpperCase());
        }

        Query countQuery = this.entityManager.createNativeQuery("SELECT COUNT(*) FROM WAREHOUSE" + where);
        params.forEach(countQuery::setParameter);
        long total = ((Number) countQuery.getSingleResult()).longValue();
        if (total == 0) {
            return new PageResponse<>(List.of(), request.getPage(), request.getSize(), 0);
        }

        Query dataQuery = this.entityManager.createNativeQuery(
                "SELECT * FROM WAREHOUSE" + where + " ORDER BY WAREHOUSE_CODE ASC", Warehouse.class);
        params.forEach(dataQuery::setParameter);
        dataQuery.setFirstResult(request.getPage() * request.getSize());
        dataQuery.setMaxResults(request.getSize());

        return new PageResponse<>(dataQuery.getResultList(), request.getPage(), request.getSize(), total);
    }
}

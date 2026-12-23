package com.viettel.erp.common.util;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Tiện ích cho repository gọi thủ tục / SQL bằng JDBC (xem {@code ExampleItemCustomRepositoryImpl}).
 */
public final class DBUtils {

    private DBUtils() {
    }

    /**
     * Chuỗi gọi thủ tục: {@code prepareCallStored("EXAMPLE_ITEM_STAT_BY_STATUS", 2)}
     * → <code>{call EXAMPLE_ITEM_STAT_BY_STATUS(?,?)}</code>.
     */
    public static String prepareCallStored(String procedure, int numberParams) {
        String params = String.join(",", Collections.nCopies(numberParams, "?"));
        return "{call %s(%s)}".formatted(procedure, params);
    }

    /**
     * Đổ dòng hiện tại của {@code resultSet} vào {@code object}: cột khớp field theo tên, không phân biệt hoa thường
     * và bỏ qua dấu gạch dưới ({@code TOTAL_PRICE} → {@code totalPrice}). Field không có cột tương ứng giữ nguyên.
     * Hỗ trợ: Integer, Long, Double, BigDecimal, String, Boolean, LocalDateTime (và kiểu nguyên thuỷ tương ứng).
     */
    public static <T> T passDBDataToObject(T object, ResultSet resultSet, Class<T> clazz) throws SQLException {
        ResultSetMetaData metaData = resultSet.getMetaData();
        Map<String, String> columnByNormalizedName = new HashMap<>();
        for (int i = 1; i <= metaData.getColumnCount(); i++) {
            String column = metaData.getColumnLabel(i);
            columnByNormalizedName.put(column.replace("_", "").toLowerCase(), column);
        }
        for (Field field : clazz.getDeclaredFields()) {
            String column = columnByNormalizedName.get(field.getName().toLowerCase());
            if (column == null) {
                continue;
            }
            Object value = readColumn(resultSet, column, field.getType());
            if (value == null && field.getType().isPrimitive()) {
                continue;
            }
            try {
                field.setAccessible(true);
                field.set(object, value);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Không gán được field " + field.getName(), e);
            }
        }
        return object;
    }

    private static Object readColumn(ResultSet rs, String column, Class<?> type) throws SQLException {
        if (type == String.class) {
            String value = rs.getString(column);
            return value == null ? null : value.trim();
        }
        if (type == BigDecimal.class) {
            return rs.getBigDecimal(column);
        }
        if (type == LocalDateTime.class) {
            Timestamp value = rs.getTimestamp(column);
            return value == null ? null : value.toLocalDateTime();
        }
        Object value;
        if (type == Integer.class || type == int.class) {
            value = rs.getInt(column);
        } else if (type == Long.class || type == long.class) {
            value = rs.getLong(column);
        } else if (type == Double.class || type == double.class) {
            value = rs.getDouble(column);
        } else if (type == Boolean.class || type == boolean.class) {
            value = rs.getBoolean(column);
        } else {
            return null;
        }
        return rs.wasNull() ? null : value;
    }

    public static void setIntOrNull(CallableStatement cs, int index, Integer value) throws SQLException {
        if (value == null) {
            cs.setNull(index, Types.INTEGER);
        } else {
            cs.setInt(index, value);
        }
    }

    public static void setLongOrNull(CallableStatement cs, int index, Long value) throws SQLException {
        if (value == null) {
            cs.setNull(index, Types.BIGINT);
        } else {
            cs.setLong(index, value);
        }
    }

    /**
     * Chuỗi rỗng / toàn khoảng trắng được coi là null.
     */
    public static void setStringOrNull(CallableStatement cs, int index, String value) throws SQLException {
        if (value == null || value.isBlank()) {
            cs.setNull(index, Types.VARCHAR);
        } else {
            cs.setString(index, value.trim());
        }
    }
}

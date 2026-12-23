-- Sinh dữ liệu mẫu cho hệ thống quản lý kho:
--   - 3 kho: K01, K02, K03
--   - 200 sản phẩm: SP001..SP200
--   - 2.000 phiếu trải đều trong 6 tháng gần nhất (IMPORT / EXPORT / TRANSFER; CONFIRMED / DRAFT / CANCELLED)
--   - Bảng STOCK khớp 100% với tổng hợp các phiếu CONFIRMED.
-- Yêu cầu: chạy sau scripts/db/23122026_1_inventory_schema.sql trên schema trống.

DECLARE
    TYPE t_num_map IS TABLE OF NUMBER INDEX BY VARCHAR2(40);
    TYPE t_id_arr IS TABLE OF NUMBER INDEX BY PLS_INTEGER;
    TYPE t_str_arr IS TABLE OF VARCHAR2(50) INDEX BY PLS_INTEGER;
    TYPE t_used_map IS TABLE OF BOOLEAN INDEX BY PLS_INTEGER;

    v_wh_ids       t_id_arr;
    v_prod_ids     t_id_arr;
    v_units        t_str_arr;
    v_balances     t_num_map;
    v_used         t_used_map;

    v_base_ts      TIMESTAMP := SYSTIMESTAMP - INTERVAL '180' DAY;
    v_trans_id     NUMBER;
    v_trans_code   VARCHAR2(50);
    v_trans_type   VARCHAR2(20);
    v_status       VARCHAR2(20);
    v_wh_idx       PLS_INTEGER;
    v_to_wh_idx    PLS_INTEGER;
    v_wh_id        NUMBER;
    v_to_wh_id     NUMBER;
    v_prod_idx     PLS_INTEGER;
    v_prod_id      NUMBER;
    v_line_cnt     PLS_INTEGER;
    v_qty          NUMBER;
    v_avail        NUMBER;
    v_key          VARCHAR2(40);
    v_dest_key     VARCHAR2(40);
    v_created_ts   TIMESTAMP;
    v_confirmed_ts TIMESTAMP;
    v_rand         NUMBER;
    v_bal          NUMBER;
    v_idx_key      VARCHAR2(40);
    v_pos          PLS_INTEGER;
    v_wh_part      NUMBER;
    v_prod_part    NUMBER;
    v_added        PLS_INTEGER;
    v_attempts     PLS_INTEGER;
BEGIN
    v_units(1) := 'Cái';
    v_units(2) := 'Hộp';
    v_units(3) := 'Thùng';
    v_units(4) := 'Kg';
    v_units(5) := 'Bộ';

    -- 1. Tạo 3 kho
    FOR i IN 1 .. 3 LOOP
        SELECT WAREHOUSE_SEQ.NEXTVAL INTO v_wh_ids(i) FROM DUAL;
        INSERT INTO WAREHOUSE (WAREHOUSE_ID, WAREHOUSE_CODE, NAME, ADDRESS, STATUS, VERSION, CREATED_DATE)
        VALUES (v_wh_ids(i),
                'K' || LPAD(i, 2, '0'),
                CASE i
                    WHEN 1 THEN 'Kho Hà Nội'
                    WHEN 2 THEN 'Kho Đà Nẵng'
                    ELSE 'Kho TP.HCM'
                END,
                CASE i
                    WHEN 1 THEN 'KCN Bắc Thăng Long, Hà Nội'
                    WHEN 2 THEN 'KCN Hòa Khánh, Đà Nẵng'
                    ELSE 'KCN Tân Bình, TP.HCM'
                END,
                'ACTIVE', 0, v_base_ts);
    END LOOP;

    -- 2. Tạo 200 sản phẩm
    FOR i IN 1 .. 200 LOOP
        SELECT PRODUCT_SEQ.NEXTVAL INTO v_prod_ids(i) FROM DUAL;
        INSERT INTO PRODUCT (PRODUCT_ID, PRODUCT_CODE, NAME, UNIT, STATUS, VERSION, CREATED_DATE)
        VALUES (v_prod_ids(i),
                'SP' || LPAD(i, 3, '0'),
                'Sản phẩm mẫu ' || LPAD(i, 3, '0'),
                v_units(MOD(i - 1, 5) + 1),
                'ACTIVE', 0, v_base_ts);
    END LOOP;

    -- 3. Giai đoạn đầu: 300 phiếu IMPORT (CONFIRMED) phủ tồn kho cho cả 3 kho và 200 sản phẩm
    FOR t IN 1 .. 300 LOOP
        SELECT STOCK_TRANS_SEQ.NEXTVAL INTO v_trans_id FROM DUAL;
        v_trans_code := 'PN-' || LPAD(t, 5, '0');
        v_wh_idx := MOD(t - 1, 3) + 1;
        v_wh_id := v_wh_ids(v_wh_idx);
        v_created_ts := v_base_ts + NUMTODSINTERVAL(FLOOR((t - 1) / 300 * 30 * 86400), 'SECOND');
        v_confirmed_ts := v_created_ts + NUMTODSINTERVAL(600, 'SECOND');

        INSERT INTO STOCK_TRANS (TRANS_ID, TRANS_CODE, TRANS_TYPE, WAREHOUSE_ID, TO_WAREHOUSE_ID,
                                 STATUS, NOTE, CREATED_DATE, CONFIRMED_DATE, VERSION)
        VALUES (v_trans_id, v_trans_code, 'IMPORT', v_wh_id, NULL,
                'CONFIRMED', 'Nhập kho đầu kỳ mẫu #' || t, v_created_ts, v_confirmed_ts, 1);

        -- Mỗi phiếu nhập 2 sản phẩm liên tiếp để phủ đủ 200 SP x 3 kho
        FOR l IN 0 .. 1 LOOP
            v_prod_idx := MOD((t - 1) * 2 + l, 200) + 1;
            v_prod_id := v_prod_ids(v_prod_idx);
            v_qty := 120 + MOD(t * 7 + l * 13, 180);

            INSERT INTO STOCK_TRANS_DETAIL (DETAIL_ID, TRANS_ID, PRODUCT_ID, QUANTITY)
            VALUES (STOCK_TRANS_DETAIL_SEQ.NEXTVAL, v_trans_id, v_prod_id, v_qty);

            v_key := v_wh_idx || ':' || v_prod_idx;
            IF v_balances.EXISTS(v_key) THEN
                v_balances(v_key) := v_balances(v_key) + v_qty;
            ELSE
                v_balances(v_key) := v_qty;
            END IF;
        END LOOP;
    END LOOP;

    -- 4. Giai đoạn sau: 1.700 phiếu hỗn hợp IMPORT / EXPORT / TRANSFER trải trong ngày 31..180
    FOR t IN 301 .. 2000 LOOP
        SELECT STOCK_TRANS_SEQ.NEXTVAL INTO v_trans_id FROM DUAL;
        v_rand := MOD(t * 37 + 13, 100);

        IF v_rand < 40 THEN
            v_trans_type := 'IMPORT';
            v_trans_code := 'PN-' || LPAD(t, 5, '0');
        ELSIF v_rand < 82 THEN
            v_trans_type := 'EXPORT';
            v_trans_code := 'PX-' || LPAD(t, 5, '0');
        ELSE
            v_trans_type := 'TRANSFER';
            v_trans_code := 'PC-' || LPAD(t, 5, '0');
        END IF;

        v_wh_idx := MOD(t * 3 + 1, 3) + 1;
        v_wh_id := v_wh_ids(v_wh_idx);
        IF v_trans_type = 'TRANSFER' THEN
            v_to_wh_idx := MOD(v_wh_idx, 3) + 1;
            v_to_wh_id := v_wh_ids(v_to_wh_idx);
        ELSE
            v_to_wh_idx := NULL;
            v_to_wh_id := NULL;
        END IF;

        -- ~85% CONFIRMED, ~8% DRAFT, ~7% CANCELLED
        IF MOD(t, 15) = 0 THEN
            v_status := 'CANCELLED';
        ELSIF MOD(t, 13) = 0 THEN
            v_status := 'DRAFT';
        ELSE
            v_status := 'CONFIRMED';
        END IF;

        v_created_ts := v_base_ts + NUMTODSINTERVAL(
            30 * 86400 + FLOOR((t - 300) / 1700 * 149 * 86400) + MOD(t * 17, 3600),
            'SECOND'
        );
        IF v_created_ts > SYSTIMESTAMP - INTERVAL '10' MINUTE THEN
            v_created_ts := SYSTIMESTAMP - INTERVAL '10' MINUTE;
        END IF;

        IF v_status = 'CONFIRMED' THEN
            v_confirmed_ts := v_created_ts + NUMTODSINTERVAL(300, 'SECOND');
        ELSE
            v_confirmed_ts := NULL;
        END IF;

        v_line_cnt := 1 + MOD(t, 3);
        v_used.DELETE;
        v_added := 0;
        v_attempts := 0;

        -- Kiểm tra và chọn trước các dòng hợp lệ để EXPORT / TRANSFER không bao giờ làm tồn âm
        INSERT INTO STOCK_TRANS (TRANS_ID, TRANS_CODE, TRANS_TYPE, WAREHOUSE_ID, TO_WAREHOUSE_ID,
                                 STATUS, NOTE, CREATED_DATE, CONFIRMED_DATE, VERSION)
        VALUES (v_trans_id, v_trans_code, v_trans_type, v_wh_id, v_to_wh_id,
                v_status, 'Phiếu mẫu tự sinh ' || v_trans_code, v_created_ts, v_confirmed_ts,
                CASE WHEN v_status = 'DRAFT' THEN 0 ELSE 1 END);

        WHILE v_added < v_line_cnt AND v_attempts < 20 LOOP
            v_attempts := v_attempts + 1;
            v_prod_idx := MOD(t * 19 + v_attempts * 11, 200) + 1;
            IF NOT v_used.EXISTS(v_prod_idx) THEN
                v_prod_id := v_prod_ids(v_prod_idx);
                v_key := v_wh_idx || ':' || v_prod_idx;
                IF v_balances.EXISTS(v_key) THEN
                    v_avail := v_balances(v_key);
                ELSE
                    v_avail := 0;
                END IF;

                IF v_trans_type = 'IMPORT' OR v_status <> 'CONFIRMED' THEN
                    v_qty := 5 + MOD(t + v_attempts * 3, 25);
                    INSERT INTO STOCK_TRANS_DETAIL (DETAIL_ID, TRANS_ID, PRODUCT_ID, QUANTITY)
                    VALUES (STOCK_TRANS_DETAIL_SEQ.NEXTVAL, v_trans_id, v_prod_id, v_qty);
                    IF v_trans_type = 'IMPORT' AND v_status = 'CONFIRMED' THEN
                        v_balances(v_key) := v_avail + v_qty;
                    END IF;
                    v_used(v_prod_idx) := TRUE;
                    v_added := v_added + 1;
                ELSIF v_avail >= 5 THEN
                    v_qty := LEAST(v_avail, 5 + MOD(t + v_attempts * 3, 15));
                    INSERT INTO STOCK_TRANS_DETAIL (DETAIL_ID, TRANS_ID, PRODUCT_ID, QUANTITY)
                    VALUES (STOCK_TRANS_DETAIL_SEQ.NEXTVAL, v_trans_id, v_prod_id, v_qty);
                    v_balances(v_key) := v_avail - v_qty;
                    IF v_trans_type = 'TRANSFER' THEN
                        v_dest_key := v_to_wh_idx || ':' || v_prod_idx;
                        IF v_balances.EXISTS(v_dest_key) THEN
                            v_balances(v_dest_key) := v_balances(v_dest_key) + v_qty;
                        ELSE
                            v_balances(v_dest_key) := v_qty;
                        END IF;
                    END IF;
                    v_used(v_prod_idx) := TRUE;
                    v_added := v_added + 1;
                END IF;
            END IF;
        END LOOP;

        -- Nếu không tìm đủ tồn cho EXPORT/TRANSFER thì xóa phiếu rỗng và bỏ qua.
        IF v_added = 0 THEN
            DELETE FROM STOCK_TRANS WHERE TRANS_ID = v_trans_id;
        END IF;
    END LOOP;

    -- 5. Đổ bảng STOCK từ số dư đã theo dõi (khớp tuyệt đối với các phiếu CONFIRMED)
    v_idx_key := v_balances.FIRST;
    WHILE v_idx_key IS NOT NULL LOOP
        v_bal := v_balances(v_idx_key);
        v_pos := INSTR(v_idx_key, ':');
        v_wh_part := TO_NUMBER(SUBSTR(v_idx_key, 1, v_pos - 1));
        v_prod_part := TO_NUMBER(SUBSTR(v_idx_key, v_pos + 1));

        INSERT INTO STOCK (STOCK_ID, WAREHOUSE_ID, PRODUCT_ID, QUANTITY, VERSION, UPDATED_DATE)
        VALUES (STOCK_SEQ.NEXTVAL, v_wh_ids(v_wh_part), v_prod_ids(v_prod_part), v_bal, 0, SYSTIMESTAMP);

        v_idx_key := v_balances.NEXT(v_idx_key);
    END LOOP;

    COMMIT;
END;
/

-- Truy vấn kiểm tra đối chiếu: kết quả mong đợi là 0 dòng sai lệch.
SELECT s.WAREHOUSE_ID,
       s.PRODUCT_ID,
       s.QUANTITY        AS STOCK_QTY,
       NVL(c.CALC_QTY, 0) AS CONFIRMED_QTY
FROM STOCK s
FULL OUTER JOIN (
    SELECT m.WAREHOUSE_ID,
           m.PRODUCT_ID,
           SUM(m.DELTA_QTY) AS CALC_QTY
    FROM (
        SELECT t.WAREHOUSE_ID,
               d.PRODUCT_ID,
               CASE
                   WHEN t.TRANS_TYPE = 'IMPORT' THEN d.QUANTITY
                   ELSE -d.QUANTITY
               END AS DELTA_QTY
        FROM STOCK_TRANS t
        JOIN STOCK_TRANS_DETAIL d ON d.TRANS_ID = t.TRANS_ID
        WHERE t.STATUS = 'CONFIRMED'
        UNION ALL
        SELECT t.TO_WAREHOUSE_ID AS WAREHOUSE_ID,
               d.PRODUCT_ID,
               d.QUANTITY        AS DELTA_QTY
        FROM STOCK_TRANS t
        JOIN STOCK_TRANS_DETAIL d ON d.TRANS_ID = t.TRANS_ID
        WHERE t.STATUS = 'CONFIRMED'
          AND t.TRANS_TYPE = 'TRANSFER'
    ) m
    GROUP BY m.WAREHOUSE_ID, m.PRODUCT_ID
) c ON c.WAREHOUSE_ID = s.WAREHOUSE_ID AND c.PRODUCT_ID = s.PRODUCT_ID
WHERE NVL(s.QUANTITY, 0) <> NVL(c.CALC_QTY, 0);

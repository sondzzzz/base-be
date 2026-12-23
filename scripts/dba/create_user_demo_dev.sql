-- Tạo user thực hành demo_dev. Người quản trị DB chạy một lần bằng tài khoản có quyền DBA,
-- tại đúng database / PDB mà ứng dụng sẽ kết nối. Thay <MAT_KHAU> trước khi chạy.
-- Tablespace USERS / TEMP là tên mặc định; kiểm tra bằng:
--   SELECT tablespace_name, contents FROM dba_tablespaces;

CREATE USER demo_dev IDENTIFIED BY "<MAT_KHAU>"
    DEFAULT TABLESPACE USERS
    TEMPORARY TABLESPACE TEMP
    QUOTA 200M ON USERS;

-- Đăng nhập và tạo đối tượng trong schema của chính mình
GRANT CREATE SESSION TO demo_dev;
GRANT CREATE TABLE, CREATE VIEW, CREATE SEQUENCE, CREATE PROCEDURE, CREATE TRIGGER TO demo_dev;

-- Về sau, khi cần thao tác trên bảng / thủ tục có sẵn của schema khác, cấp riêng từng đối tượng, ví dụ:
-- GRANT SELECT ON ERP.<TEN_BANG> TO demo_dev;
-- GRANT SELECT, INSERT, UPDATE ON ERP.<TEN_BANG> TO demo_dev;
-- GRANT EXECUTE ON ERP.<TEN_THU_TUC> TO demo_dev;

-- Thu hồi khi kết thúc đợt thực tập:
-- DROP USER demo_dev CASCADE;

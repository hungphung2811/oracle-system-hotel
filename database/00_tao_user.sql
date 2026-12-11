-- Tạo user sở hữu schema khách sạn. Chạy bằng SYS hoặc user có quyền DBA (SQL*Plus / SQLcl).
-- Chỉ dùng khi tự cài Oracle. Container trong docker-compose.yml không cần file này: image tự tạo hotel_admin.
-- Mật khẩu nhập lúc chạy, không lưu trong repo.
ALTER SESSION SET CONTAINER = FREEPDB1;

ACCEPT hotel_password CHAR PROMPT 'Mật khẩu cho hotel_admin: ' HIDE

CREATE USER hotel_admin IDENTIFIED BY "&hotel_password"
  QUOTA UNLIMITED ON users;

GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE, CREATE VIEW,
      CREATE PROCEDURE, CREATE TRIGGER TO hotel_admin;

UNDEFINE hotel_password

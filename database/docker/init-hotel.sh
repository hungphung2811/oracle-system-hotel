#!/bin/bash
# Chạy trong container gvenzl/oracle-free lúc khởi tạo lần đầu: dựng schema khách sạn bằng user APP_USER.
# Image tự chạy file *.sql bằng SYS ở CDB gốc, không đúng schema, nên dùng script này thay cho mount *.sql.
# Thư mục /hotel-sql là database/ của repo (chỉ đọc). Bỏ 00_tao_user.sql vì APP_USER do image tạo.
set -e
for f in /hotel-sql/01_schema.sql /hotel-sql/02_procedures.sql /hotel-sql/03_du_lieu_mau.sql /hotel-sql/04_admin.sql; do
  echo "HOTEL: chạy $f"
  printf 'WHENEVER SQLERROR EXIT SQL.SQLCODE\n@%s\nexit\n' "$f" |
    sqlplus -s "${APP_USER}/${APP_USER_PASSWORD}@//localhost/${ORACLE_DATABASE:-FREEPDB1}"
done

#!/bin/bash
# Una base y un usuario por proyecto (prod y test comparten la base). Corre solo cuando el volumen mysql-data está vacío.
# Las contraseñas vienen de infra/.env (no del repo).
set -euo pipefail

: "${PRO1_DB_PASS:?Falta PRO1_DB_PASS}" "${PRO2_DB_PASS:?Falta PRO2_DB_PASS}" "${PRO3_DB_PASS:?Falta PRO3_DB_PASS}"

mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CREATE DATABASE IF NOT EXISTS pro1_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'pro1'@'%' IDENTIFIED BY '${PRO1_DB_PASS}';
GRANT ALL ON pro1_db.* TO 'pro1'@'%';

CREATE DATABASE IF NOT EXISTS pro2_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'pro2'@'%' IDENTIFIED BY '${PRO2_DB_PASS}';
GRANT ALL ON pro2_db.* TO 'pro2'@'%';

CREATE DATABASE IF NOT EXISTS pro3_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'pro3'@'%' IDENTIFIED BY '${PRO3_DB_PASS}';
GRANT ALL ON pro3_db.* TO 'pro3'@'%';

FLUSH PRIVILEGES;
SQL

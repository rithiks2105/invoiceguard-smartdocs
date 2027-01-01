-- Execute as a local MySQL administrator after changing the placeholder password.
CREATE DATABASE IF NOT EXISTS invoiceguard CHARACTER SET utf8mb4;
CREATE USER 'invoiceguard'@'localhost' IDENTIFIED BY 'REPLACE_WITH_YOUR_PASSWORD';
GRANT ALL PRIVILEGES ON invoiceguard.* TO 'invoiceguard'@'localhost';

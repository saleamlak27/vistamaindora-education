-- VistaMindora Education - Secure Payment Gateway Module Schema (MySQL 8+ / MariaDB 10.6+)
-- Compatible with Apache / XAMPP and production PHP 8.2 hosting.

CREATE DATABASE IF NOT EXISTS vistamindora_edu
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE vistamindora_edu;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  full_name VARCHAR(120) NOT NULL,
  email VARCHAR(160) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('student', 'admin') NOT NULL DEFAULT 'student',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS courses (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(160) NOT NULL,
  description TEXT NOT NULL,
  price_usd DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  price_etb DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  asset_path VARCHAR(255) NULL,
  published TINYINT(1) NOT NULL DEFAULT 1,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payment_providers (
  code VARCHAR(32) PRIMARY KEY,
  display_name VARCHAR(80) NOT NULL,
  mode ENUM('manual', 'api_hybrid', 'api') NOT NULL DEFAULT 'manual',
  currency ENUM('USD', 'ETB') NOT NULL DEFAULT 'USD',
  enabled TINYINT(1) NOT NULL DEFAULT 1,
  instructions TEXT NULL,
  account_details TEXT NULL,
  supports_webhook TINYINT(1) NOT NULL DEFAULT 0,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payment_transactions (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  reference VARCHAR(64) NOT NULL UNIQUE,
  provider_code VARCHAR(32) NOT NULL,
  student_id BIGINT UNSIGNED NOT NULL,
  course_id BIGINT UNSIGNED NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  currency ENUM('USD', 'ETB') NOT NULL,
  student_receipt_ref VARCHAR(120) NULL,
  provider_tx_id VARCHAR(120) NULL,
  status ENUM('Pending', 'Processing', 'Paid', 'Failed', 'Rejected', 'Refunded') NOT NULL DEFAULT 'Pending',
  admin_note VARCHAR(500) NULL,
  verified_by BIGINT UNSIGNED NULL,
  verified_at DATETIME NULL,
  payment_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_tx_provider FOREIGN KEY (provider_code) REFERENCES payment_providers(code),
  CONSTRAINT fk_tx_student FOREIGN KEY (student_id) REFERENCES users(id),
  CONSTRAINT fk_tx_course FOREIGN KEY (course_id) REFERENCES courses(id),
  CONSTRAINT fk_tx_verifier FOREIGN KEY (verified_by) REFERENCES users(id),
  INDEX idx_tx_student (student_id),
  INDEX idx_tx_course (course_id),
  INDEX idx_tx_status (status),
  INDEX idx_tx_provider_tx (provider_code, provider_tx_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS enrollments (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  course_id BIGINT UNSIGNED NOT NULL,
  transaction_id BIGINT UNSIGNED NOT NULL,
  access_status ENUM('active', 'revoked') NOT NULL DEFAULT 'active',
  unlocked_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_enrollment_user_course (user_id, course_id),
  CONSTRAINT fk_enr_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_enr_course FOREIGN KEY (course_id) REFERENCES courses(id),
  CONSTRAINT fk_enr_tx FOREIGN KEY (transaction_id) REFERENCES payment_transactions(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payment_audit_logs (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  transaction_id BIGINT UNSIGNED NOT NULL,
  actor_id BIGINT UNSIGNED NULL,
  actor_label VARCHAR(120) NOT NULL,
  previous_status VARCHAR(32) NULL,
  new_status VARCHAR(32) NOT NULL,
  note VARCHAR(500) NULL,
  ip_address VARCHAR(64) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_audit_tx FOREIGN KEY (transaction_id) REFERENCES payment_transactions(id),
  INDEX idx_audit_tx (transaction_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS webhook_events (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  provider_code VARCHAR(32) NOT NULL,
  event_id VARCHAR(128) NOT NULL,
  event_type VARCHAR(80) NOT NULL,
  signature_valid TINYINT(1) NOT NULL DEFAULT 0,
  payload_hash CHAR(64) NOT NULL,
  processed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_webhook_provider_event (provider_code, event_id)
) ENGINE=InnoDB;

INSERT INTO payment_providers (code, display_name, mode, currency, enabled, instructions, account_details, supports_webhook)
VALUES
  ('GREY_USA', 'Grey USA Bank (ACH / Wire)', 'api_hybrid', 'USD', 1,
   'Transfer the exact USD amount via ACH/Wire and include the unique payment reference as the memo/reference. Automated confirmation uses Grey Business API webhooks (transaction.received) when configured; otherwise an administrator reconciles the deposit manually.',
   'Set GREY_BANK_DETAILS in server .env', 1),
  ('TELEBIRR', 'Telebirr', 'manual', 'ETB', 1,
   'Send the exact ETB amount via Telebirr and enter your Telebirr receipt number. Course access unlocks only after verification.',
   'Set TELEBIRR_ACCOUNT_DETAILS in server .env', 0),
  ('CBE_BIRR', 'CBE Birr / Bank', 'manual', 'ETB', 1,
   'Transfer the exact ETB amount to our Commercial Bank of Ethiopia account and enter your FT/receipt reference. Access unlocks after verification.',
   'Set CBE_ACCOUNT_DETAILS in server .env', 0),
  ('MANUAL_BANK', 'Manual Bank Transfer', 'manual', 'USD', 1,
   'Use manual bank transfer when automated checkout is unavailable. Include your unique payment reference on the wire/deposit slip.',
   'Set MANUAL_BANK_DETAILS in server .env', 0)
ON DUPLICATE KEY UPDATE display_name = VALUES(display_name);

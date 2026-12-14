-- =====================================================================
-- PharmaStock - database schema (MySQL 8 / MariaDB 10.5+)
-- Safe to run on an existing database: every statement is CREATE ... IF NOT EXISTS
-- and nothing is dropped or deleted.
--
-- Usage:   mysql -u <user> -p < pharmastock_db.sql
-- To use a different database name, change the two lines below (and DB_NAME in .env).
-- NOTE: the application can also create/update these tables itself on first start
-- (spring.jpa.hibernate.ddl-auto=update), so running this script is optional.
-- Generated from the JPA entities so that table/column names match exactly.
-- =====================================================================
CREATE DATABASE IF NOT EXISTS `pharmastock` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `pharmastock`;

CREATE TABLE IF NOT EXISTS `customers` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  `phone` VARCHAR(30) NOT NULL,
  `email` VARCHAR(100) NULL,
  `address` VARCHAR(255) NULL,
  `registered_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `medicine_categories` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(80) NOT NULL,
  `description` VARCHAR(255) NULL,
  `active` BIT(1) NOT NULL DEFAULT b'1',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_medicine_categories_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `medicines` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(40) NOT NULL,
  `name` VARCHAR(150) NOT NULL,
  `generic_name` VARCHAR(150) NULL,
  `brand` VARCHAR(100) NULL,
  `manufacturer` VARCHAR(120) NULL,
  `category_id` BIGINT NULL,
  `strength` VARCHAR(60) NULL,
  `dosage_form` VARCHAR(60) NULL,
  `hsn_code` VARCHAR(20) NULL,
  `tax_rate` DECIMAL(5,2) NOT NULL,
  `purchase_price` DECIMAL(12,2) NOT NULL,
  `selling_price` DECIMAL(12,2) NOT NULL,
  `reorder_level` INT NOT NULL DEFAULT 0,
  `barcode` VARCHAR(50) NULL,
  `description` VARCHAR(500) NULL,
  `requires_prescription` BIT(1) NOT NULL DEFAULT b'0',
  `active` BIT(1) NOT NULL DEFAULT b'1',
  `created_at` DATETIME(6) NULL,
  `updated_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_medicines_code` (`code`),
  UNIQUE KEY `uk_medicines_barcode` (`barcode`),
  CONSTRAINT `fk_medicines_category_id` FOREIGN KEY (`category_id`) REFERENCES `medicine_categories` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `pharmacy_profile` (
  `id` BIGINT NOT NULL,
  `name` VARCHAR(150) NOT NULL,
  `address` VARCHAR(255) NULL,
  `phone` VARCHAR(30) NULL,
  `email` VARCHAR(100) NULL,
  `gstin` VARCHAR(20) NULL,
  `drug_license` VARCHAR(100) NULL,
  `invoice_footer` VARCHAR(255) NULL,
  `invoice_prefix` VARCHAR(10) NULL,
  `po_prefix` VARCHAR(10) NULL,
  `return_prefix` VARCHAR(10) NULL,
  `invoice_counter` BIGINT NOT NULL DEFAULT 0,
  `po_counter` BIGINT NOT NULL DEFAULT 0,
  `return_counter` BIGINT NOT NULL DEFAULT 0,
  `expiry_alert_days` INT NOT NULL DEFAULT 0,
  `default_reorder_level` INT NOT NULL DEFAULT 0,
  `max_staff_discount_percent` DECIMAL(5,2) NULL,
  `max_manager_discount_percent` DECIMAL(5,2) NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `roles` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(30) NOT NULL,
  `display_name` VARCHAR(60) NULL,
  `description` VARCHAR(255) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_roles_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `suppliers` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(150) NOT NULL,
  `contact_person` VARCHAR(100) NULL,
  `phone` VARCHAR(30) NOT NULL,
  `email` VARCHAR(100) NULL,
  `address` VARCHAR(255) NULL,
  `gst_number` VARCHAR(20) NULL,
  `license_number` VARCHAR(100) NULL,
  `payment_terms` VARCHAR(100) NULL,
  `active` BIT(1) NOT NULL DEFAULT b'1',
  `created_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `users` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `full_name` VARCHAR(100) NOT NULL,
  `username` VARCHAR(50) NOT NULL,
  `email` VARCHAR(100) NOT NULL,
  `password_hash` VARCHAR(100) NOT NULL,
  `role_id` BIGINT NOT NULL,
  `active` BIT(1) NOT NULL DEFAULT b'1',
  `created_at` DATETIME(6) NULL,
  `last_login` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_username` (`username`),
  UNIQUE KEY `uk_users_email` (`email`),
  CONSTRAINT `fk_users_role_id` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `activity_logs` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NULL,
  `username` VARCHAR(50) NULL,
  `action` VARCHAR(40) NOT NULL,
  `description` VARCHAR(500) NOT NULL,
  `entity_ref` VARCHAR(80) NULL,
  `ip_address` VARCHAR(45) NULL,
  `created_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_activity_logs_user_id` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `notifications` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `type` VARCHAR(30) NOT NULL,
  `priority` VARCHAR(10) NOT NULL,
  `title` VARCHAR(120) NOT NULL,
  `message` VARCHAR(500) NOT NULL,
  `link` VARCHAR(200) NULL,
  `read_flag` BIT(1) NOT NULL DEFAULT b'0',
  `dedupe_key` VARCHAR(150) NULL,
  `created_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_notif_user_read` (`user_id`,`read_flag`),
  CONSTRAINT `fk_notifications_user_id` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `purchase_orders` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `po_number` VARCHAR(40) NOT NULL,
  `supplier_id` BIGINT NOT NULL,
  `order_date` DATE NULL,
  `expected_date` DATE NULL,
  `status` VARCHAR(30) NOT NULL,
  `supplier_invoice_number` VARCHAR(60) NULL,
  `notes` VARCHAR(500) NULL,
  `subtotal` DECIMAL(12,2) NULL,
  `discount_total` DECIMAL(12,2) NULL,
  `tax_total` DECIMAL(12,2) NULL,
  `grand_total` DECIMAL(12,2) NULL,
  `paid_amount` DECIMAL(12,2) NULL,
  `created_by` BIGINT NULL,
  `created_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_purchase_orders_po_number` (`po_number`),
  CONSTRAINT `fk_purchase_orders_supplier_id` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`id`),
  CONSTRAINT `fk_purchase_orders_created_by` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `sales` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `invoice_number` VARCHAR(40) NOT NULL,
  `customer_id` BIGINT NULL,
  `sale_date` DATETIME(6) NULL,
  `subtotal` DECIMAL(12,2) NULL,
  `discount_percent` DECIMAL(5,2) NULL,
  `discount_amount` DECIMAL(12,2) NULL,
  `tax_amount` DECIMAL(12,2) NULL,
  `grand_total` DECIMAL(12,2) NULL,
  `payment_method` VARCHAR(20) NOT NULL,
  `status` VARCHAR(20) NOT NULL,
  `cancel_reason` VARCHAR(255) NULL,
  `notes` VARCHAR(255) NULL,
  `prescription_verified` BIT(1) NOT NULL DEFAULT b'0',
  `created_by` BIGINT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sales_invoice_number` (`invoice_number`),
  CONSTRAINT `fk_sales_customer_id` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`),
  CONSTRAINT `fk_sales_created_by` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `medicine_batches` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `medicine_id` BIGINT NOT NULL,
  `supplier_id` BIGINT NULL,
  `purchase_order_id` BIGINT NULL,
  `batch_number` VARCHAR(50) NOT NULL,
  `manufacturing_date` DATE NULL,
  `expiry_date` DATE NOT NULL,
  `purchase_price` DECIMAL(12,2) NOT NULL,
  `selling_price` DECIMAL(12,2) NOT NULL,
  `quantity_received` INT NOT NULL DEFAULT 0,
  `saleable_qty` INT NOT NULL DEFAULT 0,
  `quarantined_qty` INT NOT NULL DEFAULT 0,
  `damaged_qty` INT NOT NULL DEFAULT 0,
  `expired_qty` INT NOT NULL DEFAULT 0,
  `returned_to_supplier_qty` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(6) NULL,
  `version` BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_batch_medicine_supplier_no` (`medicine_id`,`supplier_id`,`batch_number`),
  CONSTRAINT `fk_medicine_batches_medicine_id` FOREIGN KEY (`medicine_id`) REFERENCES `medicines` (`id`),
  CONSTRAINT `fk_medicine_batches_supplier_id` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`id`),
  CONSTRAINT `fk_medicine_batches_purchase_order_id` FOREIGN KEY (`purchase_order_id`) REFERENCES `purchase_orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `purchase_items` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `purchase_order_id` BIGINT NOT NULL,
  `medicine_id` BIGINT NOT NULL,
  `quantity_ordered` INT NOT NULL DEFAULT 0,
  `quantity_received` INT NOT NULL DEFAULT 0,
  `unit_price` DECIMAL(12,2) NOT NULL,
  `discount_percent` DECIMAL(5,2) NOT NULL,
  `tax_rate` DECIMAL(5,2) NOT NULL,
  `line_total` DECIMAL(12,2) NOT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_purchase_items_purchase_order_id` FOREIGN KEY (`purchase_order_id`) REFERENCES `purchase_orders` (`id`),
  CONSTRAINT `fk_purchase_items_medicine_id` FOREIGN KEY (`medicine_id`) REFERENCES `medicines` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `returns` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `return_number` VARCHAR(40) NOT NULL,
  `type` VARCHAR(20) NOT NULL,
  `sale_id` BIGINT NULL,
  `supplier_id` BIGINT NULL,
  `purchase_order_id` BIGINT NULL,
  `reason` VARCHAR(255) NOT NULL,
  `status` VARCHAR(20) NOT NULL,
  `refund_amount` DECIMAL(12,2) NULL,
  `refund_method` VARCHAR(20) NULL,
  `remarks` VARCHAR(255) NULL,
  `created_by` BIGINT NULL,
  `approved_by` BIGINT NULL,
  `created_at` DATETIME(6) NULL,
  `processed_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_returns_return_number` (`return_number`),
  CONSTRAINT `fk_returns_sale_id` FOREIGN KEY (`sale_id`) REFERENCES `sales` (`id`),
  CONSTRAINT `fk_returns_supplier_id` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`id`),
  CONSTRAINT `fk_returns_purchase_order_id` FOREIGN KEY (`purchase_order_id`) REFERENCES `purchase_orders` (`id`),
  CONSTRAINT `fk_returns_created_by` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_returns_approved_by` FOREIGN KEY (`approved_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `sale_items` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `sale_id` BIGINT NOT NULL,
  `medicine_id` BIGINT NOT NULL,
  `batch_id` BIGINT NOT NULL,
  `quantity` INT NOT NULL DEFAULT 0,
  `returned_qty` INT NOT NULL DEFAULT 0,
  `unit_price` DECIMAL(12,2) NOT NULL,
  `tax_rate` DECIMAL(5,2) NOT NULL,
  `discount_amount` DECIMAL(12,2) NOT NULL,
  `tax_amount` DECIMAL(12,2) NOT NULL,
  `line_total` DECIMAL(12,2) NOT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_sale_items_sale_id` FOREIGN KEY (`sale_id`) REFERENCES `sales` (`id`),
  CONSTRAINT `fk_sale_items_medicine_id` FOREIGN KEY (`medicine_id`) REFERENCES `medicines` (`id`),
  CONSTRAINT `fk_sale_items_batch_id` FOREIGN KEY (`batch_id`) REFERENCES `medicine_batches` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `stock_adjustments` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `batch_id` BIGINT NOT NULL,
  `medicine_id` BIGINT NOT NULL,
  `type` VARCHAR(30) NOT NULL,
  `quantity` INT NOT NULL DEFAULT 0,
  `reason` VARCHAR(255) NOT NULL,
  `performed_by` BIGINT NULL,
  `created_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_stock_adjustments_batch_id` FOREIGN KEY (`batch_id`) REFERENCES `medicine_batches` (`id`),
  CONSTRAINT `fk_stock_adjustments_medicine_id` FOREIGN KEY (`medicine_id`) REFERENCES `medicines` (`id`),
  CONSTRAINT `fk_stock_adjustments_performed_by` FOREIGN KEY (`performed_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `stock_movements` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `medicine_id` BIGINT NOT NULL,
  `batch_id` BIGINT NULL,
  `type` VARCHAR(30) NOT NULL,
  `quantity` INT NOT NULL DEFAULT 0,
  `balance_after` INT NOT NULL DEFAULT 0,
  `reference_type` VARCHAR(30) NULL,
  `reference_id` BIGINT NULL,
  `note` VARCHAR(255) NULL,
  `performed_by` BIGINT NULL,
  `created_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_stock_movements_medicine_id` FOREIGN KEY (`medicine_id`) REFERENCES `medicines` (`id`),
  CONSTRAINT `fk_stock_movements_batch_id` FOREIGN KEY (`batch_id`) REFERENCES `medicine_batches` (`id`),
  CONSTRAINT `fk_stock_movements_performed_by` FOREIGN KEY (`performed_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `payments` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `type` VARCHAR(20) NOT NULL,
  `sale_id` BIGINT NULL,
  `purchase_order_id` BIGINT NULL,
  `return_id` BIGINT NULL,
  `amount` DECIMAL(12,2) NOT NULL,
  `method` VARCHAR(20) NOT NULL,
  `reference` VARCHAR(60) NULL,
  `paid_at` DATETIME(6) NULL,
  `recorded_by` BIGINT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_payments_sale_id` FOREIGN KEY (`sale_id`) REFERENCES `sales` (`id`),
  CONSTRAINT `fk_payments_purchase_order_id` FOREIGN KEY (`purchase_order_id`) REFERENCES `purchase_orders` (`id`),
  CONSTRAINT `fk_payments_return_id` FOREIGN KEY (`return_id`) REFERENCES `returns` (`id`),
  CONSTRAINT `fk_payments_recorded_by` FOREIGN KEY (`recorded_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `return_items` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `return_id` BIGINT NOT NULL,
  `medicine_id` BIGINT NOT NULL,
  `batch_id` BIGINT NOT NULL,
  `sale_item_id` BIGINT NULL,
  `quantity` INT NOT NULL DEFAULT 0,
  `amount` DECIMAL(12,2) NULL,
  `disposition` VARCHAR(20) NULL,
  `stock_source` VARCHAR(20) NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_return_items_return_id` FOREIGN KEY (`return_id`) REFERENCES `returns` (`id`),
  CONSTRAINT `fk_return_items_medicine_id` FOREIGN KEY (`medicine_id`) REFERENCES `medicines` (`id`),
  CONSTRAINT `fk_return_items_batch_id` FOREIGN KEY (`batch_id`) REFERENCES `medicine_batches` (`id`),
  CONSTRAINT `fk_return_items_sale_item_id` FOREIGN KEY (`sale_item_id`) REFERENCES `sale_items` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

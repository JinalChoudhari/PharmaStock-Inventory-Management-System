# PharmaStock - Database Design

MySQL / MariaDB, InnoDB, utf8mb4. All primary and foreign keys are `BIGINT`; money is `DECIMAL(12,2)`; dates are `DATE`, timestamps `DATETIME(6)`.
The schema script (`Database/pharmastock_db.sql`) is generated from the JPA entities, so table and column names always match the code.

## Design rules

- Medicine master data (`medicines`) is separate from stock (`medicine_batches`). **Batch-level quantities are the source of truth**; any medicine-level stock figure is derived from batches.
- A batch keeps separate quantities per stock condition: `saleable_qty`, `quarantined_qty`, `damaged_qty`, `expired_qty` (+ `returned_to_supplier_qty`).
- Every stock change writes a row to the append-only ledger `stock_movements` (signed change of saleable units + balance after).
- Invoices, purchases and returns are never deleted: corrections are cancellations/reversals (`sales.status`, `returns`, `stock_adjustments`).
- `medicine_batches.version` supports optimistic locking; sales additionally lock batch rows (`SELECT ... FOR UPDATE`) in FEFO order.
- `pharmacy_profile` is a single-row table (id = 1) holding pharmacy details, numbering counters and system settings.

## Tables

### `customers`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| name | VARCHAR(100) | required |
| phone | VARCHAR(30) | required |
| email | VARCHAR(100) |  |
| address | VARCHAR(255) |  |
| registered_at | DATETIME(6) |  |

### `medicine_categories`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| name | VARCHAR(80) | required, unique |
| description | VARCHAR(255) |  |
| active | BIT(1) | required |

### `medicines`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| code | VARCHAR(40) | required, unique |
| name | VARCHAR(150) | required |
| generic_name | VARCHAR(150) |  |
| brand | VARCHAR(100) |  |
| manufacturer | VARCHAR(120) |  |
| category_id | BIGINT | FK -> medicine_categories |
| strength | VARCHAR(60) |  |
| dosage_form | VARCHAR(60) |  |
| hsn_code | VARCHAR(20) |  |
| tax_rate | DECIMAL(5,2) | required |
| purchase_price | DECIMAL(12,2) | required |
| selling_price | DECIMAL(12,2) | required |
| reorder_level | INT | required |
| barcode | VARCHAR(50) | unique |
| description | VARCHAR(500) |  |
| requires_prescription | BIT(1) | required |
| active | BIT(1) | required |
| created_at | DATETIME(6) |  |
| updated_at | DATETIME(6) |  |

### `pharmacy_profile`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, required |
| name | VARCHAR(150) | required |
| address | VARCHAR(255) |  |
| phone | VARCHAR(30) |  |
| email | VARCHAR(100) |  |
| gstin | VARCHAR(20) |  |
| drug_license | VARCHAR(100) |  |
| invoice_footer | VARCHAR(255) |  |
| invoice_prefix | VARCHAR(10) |  |
| po_prefix | VARCHAR(10) |  |
| return_prefix | VARCHAR(10) |  |
| invoice_counter | BIGINT | required |
| po_counter | BIGINT | required |
| return_counter | BIGINT | required |
| expiry_alert_days | INT | required |
| default_reorder_level | INT | required |
| max_staff_discount_percent | DECIMAL(5,2) |  |
| max_manager_discount_percent | DECIMAL(5,2) |  |

### `roles`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| name | VARCHAR(30) | required, unique |
| display_name | VARCHAR(60) |  |
| description | VARCHAR(255) |  |

### `suppliers`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| name | VARCHAR(150) | required |
| contact_person | VARCHAR(100) |  |
| phone | VARCHAR(30) | required |
| email | VARCHAR(100) |  |
| address | VARCHAR(255) |  |
| gst_number | VARCHAR(20) |  |
| license_number | VARCHAR(100) |  |
| payment_terms | VARCHAR(100) |  |
| active | BIT(1) | required |
| created_at | DATETIME(6) |  |

### `users`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| full_name | VARCHAR(100) | required |
| username | VARCHAR(50) | required, unique |
| email | VARCHAR(100) | required, unique |
| password_hash | VARCHAR(100) | required |
| role_id | BIGINT | required, FK -> roles |
| active | BIT(1) | required |
| created_at | DATETIME(6) |  |
| last_login | DATETIME(6) |  |

### `activity_logs`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| user_id | BIGINT | FK -> users |
| username | VARCHAR(50) |  |
| action | VARCHAR(40) | required |
| description | VARCHAR(500) | required |
| entity_ref | VARCHAR(80) |  |
| ip_address | VARCHAR(45) |  |
| created_at | DATETIME(6) |  |

### `notifications`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| user_id | BIGINT | required, FK -> users |
| type | VARCHAR(30) | required |
| priority | VARCHAR(10) | required |
| title | VARCHAR(120) | required |
| message | VARCHAR(500) | required |
| link | VARCHAR(200) |  |
| read_flag | BIT(1) | required |
| dedupe_key | VARCHAR(150) |  |
| created_at | DATETIME(6) |  |

### `purchase_orders`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| po_number | VARCHAR(40) | required, unique |
| supplier_id | BIGINT | required, FK -> suppliers |
| order_date | DATE |  |
| expected_date | DATE |  |
| status | VARCHAR(30) | required |
| supplier_invoice_number | VARCHAR(60) |  |
| notes | VARCHAR(500) |  |
| subtotal | DECIMAL(12,2) |  |
| discount_total | DECIMAL(12,2) |  |
| tax_total | DECIMAL(12,2) |  |
| grand_total | DECIMAL(12,2) |  |
| paid_amount | DECIMAL(12,2) |  |
| created_by | BIGINT | FK -> users |
| created_at | DATETIME(6) |  |

### `sales`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| invoice_number | VARCHAR(40) | required, unique |
| customer_id | BIGINT | FK -> customers |
| sale_date | DATETIME(6) |  |
| subtotal | DECIMAL(12,2) |  |
| discount_percent | DECIMAL(5,2) |  |
| discount_amount | DECIMAL(12,2) |  |
| tax_amount | DECIMAL(12,2) |  |
| grand_total | DECIMAL(12,2) |  |
| payment_method | VARCHAR(20) | required |
| status | VARCHAR(20) | required |
| cancel_reason | VARCHAR(255) |  |
| notes | VARCHAR(255) |  |
| prescription_verified | BIT(1) | required |
| created_by | BIGINT | FK -> users |

### `medicine_batches`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| medicine_id | BIGINT | required, FK -> medicines |
| supplier_id | BIGINT | FK -> suppliers |
| purchase_order_id | BIGINT | FK -> purchase_orders |
| batch_number | VARCHAR(50) | required |
| manufacturing_date | DATE |  |
| expiry_date | DATE | required |
| purchase_price | DECIMAL(12,2) | required |
| selling_price | DECIMAL(12,2) | required |
| quantity_received | INT | required |
| saleable_qty | INT | required |
| quarantined_qty | INT | required |
| damaged_qty | INT | required |
| expired_qty | INT | required |
| returned_to_supplier_qty | INT | required |
| created_at | DATETIME(6) |  |
| version | BIGINT | required |

### `purchase_items`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| purchase_order_id | BIGINT | required, FK -> purchase_orders |
| medicine_id | BIGINT | required, FK -> medicines |
| quantity_ordered | INT | required |
| quantity_received | INT | required |
| unit_price | DECIMAL(12,2) | required |
| discount_percent | DECIMAL(5,2) | required |
| tax_rate | DECIMAL(5,2) | required |
| line_total | DECIMAL(12,2) | required |

### `returns`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| return_number | VARCHAR(40) | required, unique |
| type | VARCHAR(20) | required |
| sale_id | BIGINT | FK -> sales |
| supplier_id | BIGINT | FK -> suppliers |
| purchase_order_id | BIGINT | FK -> purchase_orders |
| reason | VARCHAR(255) | required |
| status | VARCHAR(20) | required |
| refund_amount | DECIMAL(12,2) |  |
| refund_method | VARCHAR(20) |  |
| remarks | VARCHAR(255) |  |
| created_by | BIGINT | FK -> users |
| approved_by | BIGINT | FK -> users |
| created_at | DATETIME(6) |  |
| processed_at | DATETIME(6) |  |

### `sale_items`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| sale_id | BIGINT | required, FK -> sales |
| medicine_id | BIGINT | required, FK -> medicines |
| batch_id | BIGINT | required, FK -> medicine_batches |
| quantity | INT | required |
| returned_qty | INT | required |
| unit_price | DECIMAL(12,2) | required |
| tax_rate | DECIMAL(5,2) | required |
| discount_amount | DECIMAL(12,2) | required |
| tax_amount | DECIMAL(12,2) | required |
| line_total | DECIMAL(12,2) | required |

### `stock_adjustments`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| batch_id | BIGINT | required, FK -> medicine_batches |
| medicine_id | BIGINT | required, FK -> medicines |
| type | VARCHAR(30) | required |
| quantity | INT | required |
| reason | VARCHAR(255) | required |
| performed_by | BIGINT | FK -> users |
| created_at | DATETIME(6) |  |

### `stock_movements`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| medicine_id | BIGINT | required, FK -> medicines |
| batch_id | BIGINT | FK -> medicine_batches |
| type | VARCHAR(30) | required |
| quantity | INT | required |
| balance_after | INT | required |
| reference_type | VARCHAR(30) |  |
| reference_id | BIGINT |  |
| note | VARCHAR(255) |  |
| performed_by | BIGINT | FK -> users |
| created_at | DATETIME(6) |  |

### `payments`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| type | VARCHAR(20) | required |
| sale_id | BIGINT | FK -> sales |
| purchase_order_id | BIGINT | FK -> purchase_orders |
| return_id | BIGINT | FK -> returns |
| amount | DECIMAL(12,2) | required |
| method | VARCHAR(20) | required |
| reference | VARCHAR(60) |  |
| paid_at | DATETIME(6) |  |
| recorded_by | BIGINT | FK -> users |

### `return_items`

| Column | Type | Notes |
|---|---|---|
| id | BIGINT | PK, auto-increment, required |
| return_id | BIGINT | required, FK -> returns |
| medicine_id | BIGINT | required, FK -> medicines |
| batch_id | BIGINT | required, FK -> medicine_batches |
| sale_item_id | BIGINT | FK -> sale_items |
| quantity | INT | required |
| amount | DECIMAL(12,2) |  |
| disposition | VARCHAR(20) |  |
| stock_source | VARCHAR(20) |  |

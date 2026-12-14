# PharmaStock - Pharmacy Inventory Management System

A web-based pharmacy inventory, purchasing, billing and reporting application for a single pharmacy.
**Java 17 · Spring Boot 3.3 · Spring Security · Spring Data JPA / Hibernate · MySQL · Thymeleaf · Bootstrap 5 · Chart.js**

It follows the *PharmaStock Project Synopsis* (included in `Documentation/Project-Synopsis.pdf`): batch-level stock,
expiry tracking, FEFO billing, verified purchase receiving, controlled returns, alerts, reports, role-based access
and an audit trail.

> **Please read [Verification status](#verification-status) before first use** - it explains exactly what was and was not
> executed while this project was produced.

---

## 1. Quick start

### Prerequisites
| Tool | Version |
|---|---|
| JDK | 17 or newer (21 works) |
| Maven | 3.9+ (IntelliJ bundles one) |
| MySQL | 8.x (MariaDB 10.5+ also works) - running on your machine |

### Steps
1. **Unzip** the project. Open the folder in **IntelliJ IDEA** (`File > Open` -> select the unzipped `PharmaStock` folder or
   `PharmaStock-Application/pom.xml`) and let Maven import.
2. **Create your environment file**
   ```bash
   cd PharmaStock-Application
   cp .env.example .env        # Windows: copy .env.example .env
   ```
   Edit `.env` and set at least `DB_USERNAME` and `DB_PASSWORD` for your MySQL account.
3. **Run**
   - IntelliJ: open `PharmaStockApplication` and press Run. (Working directory must be `PharmaStock-Application`,
     which is IntelliJ's default for the module, so the `.env` file is found.)
   - or terminal: `cd PharmaStock-Application && mvn spring-boot:run`
   - or build a jar: `mvn clean package` then `java -jar target/pharmastock-1.0.0.jar`
4. Open **http://localhost:8080** and sign in with a demo account.

The database and all tables are **created automatically** on first start; demo data is loaded once when the user table is empty.
You do not have to run any SQL (but you can - see `Database/database_setup.txt`).

### Demo logins
| Role | Username | Password |
|---|---|---|
| Administrator | `admin` | `Admin@123` |
| Pharmacy Manager | `manager` | `Manager@123` |
| Pharmacy Staff | `staff` | `Staff@123` |
| Pharmacy Staff (2nd) | `neha` | `Staff@123` |

These are demo-only credentials stored as BCrypt hashes. **Change them (Users page / My account) before real use**, or start
with `SEED_DEMO_DATA=false` and `ADMIN_PASSWORD=<your password>` to bootstrap only an `admin` user.

---

## 2. Configuration (no credentials in code)

All secrets come from environment variables or the git-ignored `.env` file (`.env.example` is the template).

| Variable | Default | Meaning |
|---|---|---|
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | MySQL server |
| `DB_NAME` | `pharmastock` | Database name (created if missing) |
| `DB_USERNAME` / `DB_PASSWORD` | *(required)* | MySQL credentials |
| `SERVER_PORT` | `8080` | HTTP port |
| `DDL_AUTO` | `update` | Hibernate schema mode. `update` only adds missing tables/columns and never drops data. Use `none` in production if you manage the schema with the SQL script. |
| `SEED_DEMO_DATA` | `true` | Load `db/sample_data.sql` once if there are no users |
| `ADMIN_PASSWORD` | *(empty)* | With `SEED_DEMO_DATA=false`: creates user `admin` with this password when no users exist |

Real environment variables always override `.env`. In IntelliJ you can alternatively put them in *Run Configuration > Environment variables*.

Other settings in `src/main/resources/application.properties`: session timeout (30 min), return window (`pharmastock.return-window-days`, 30),
alert scan schedule (`pharmastock.alert-scan-cron`, hourly).

### Database scripts
`Database/pharmastock_db.sql` (non-destructive schema, generated from the entities), `Database/sample_data.sql` (demo data),
`Database/database_setup.txt` (instructions). The schema script is `CREATE ... IF NOT EXISTS` only, so it is safe on an existing database.

---

## 3. Roles and permissions

Enforced on the server by Spring Security (URL rules in `SecurityConfig`, plus ownership checks in services). The sidebar only shows what a role may use,
and typing a forbidden URL returns **403**.

| Area | Administrator | Pharmacy Manager | Pharmacy Staff |
|---|:--:|:--:|:--:|
| Dashboard (role-specific) | ✔ | ✔ | ✔ (own sales) |
| Medicines: view / search / stock | ✔ | ✔ | ✔ (no purchase prices) |
| Medicines: add / edit / deactivate / import / export / barcodes, categories | ✔ | ✔ | ✘ |
| Suppliers, purchase orders, receiving, supplier payments | ✔ | ✔ | ✘ |
| Inventory: batches, stock adjustments, movements | ✔ | ✔ | ✘ |
| New sale / billing, invoices, PDF | ✔ | ✔ | ✔ (own invoices only) |
| Discount limit (configurable) | up to 50 % | up to 50 % | up to 5 % |
| Cancel an invoice | ✔ | ✔ | ✘ |
| Customers | ✔ | ✔ | ✔ |
| Customer returns: raise | ✔ | ✔ | ✔ |
| Customer returns: inspect / approve / reject, supplier returns | ✔ | ✔ | ✘ |
| Alerts & notifications | ✔ | ✔ | ✔ |
| Reports (inventory & sales) | ✔ | ✔ | ✘ |
| Financial reports (purchases, supplier payments, stock valuation) | ✔ | ✘ | ✘ |
| Users, settings, activity log, API docs | ✔ | ✘ | ✘ |

---

## 4. Features

* **Dashboards** - separate Admin / Manager / Staff pages with summary cards and Chart.js charts (monthly sales, purchase vs sales, top sellers, category distribution, stock availability), recent activity.
* **Medicines & categories** - catalogue with generic name, brand, manufacturer, strength, HSN, tax, prices, reorder level, prescription flag, auto-generated codes and EAN-style barcodes, search/filter, deactivate (history preserved), **Excel import/export + template**, printable **barcode labels**.
* **Batches & expiry** - one record per received batch (supplier, mfg/expiry, prices, quantities), 30/60/90-day views, expired batches **blocked from sale**, separate saleable / quarantined / damaged / expired quantities, FEFO.
* **Suppliers** - master data, purchase history, totals paid / credits / outstanding.
* **Purchasing** - Draft → Pending → Partially Received → Received (or Cancelled). Creating an order never changes stock; **stock increases only when goods are received and verified** (batch no., dates, quantity, prices). Partial receipts, payments, printable PO.
* **Sales & billing** - search by name/generic/code or **barcode scanner** (keyboard-style USB scanners work), FEFO batch selection (splits across batches), server-side pricing, discount limits by role, tax, payment methods (cash/UPI/cards/…), prescription-verification gate, printable invoice + **PDF** (OpenPDF), invoice numbering `INV-YYYY-000001`.
* **Customers** - register (also quick-register inside billing), history, lifetime purchases.
* **Inventory** - stock overview & valuation, batch pages with full history, **manual adjustments** (increase, correction, damaged, expired write-off, quarantine, release, dispose) with mandatory reason, immutable **stock movement ledger**.
* **Returns** - *Customer*: invoice lookup, returnable-quantity validation (no repeat returns), return window, **manager inspection** → restock / quarantine / dispose (returned goods are never automatically saleable), refund recorded. *Supplier*: pick batches and stock pool, credit calculated, supplier balance updated.
* **Alerts & notifications** - low stock, out of stock, near expiry, expired, pending purchase orders, stock adjustments, sale/return events; bell with unread count, read / read-all, priority, deep links; generated after transactions and by an hourly scheduled scan.
* **Reports** (18) with filters, print, **PDF** and **Excel** export.
* **Users & security** - BCrypt, session timeout, CSRF, deactivation ends live sessions, password reset/change, last-login, **audit log** of important actions (who, what, when, IP).
* **API docs** - Swagger UI at `/swagger-ui.html` (administrators only).

### Business rules implemented
Expired / quarantined stock cannot be sold · stock can never go negative (row-locked FEFO allocation inside one DB transaction) ·
purchase receiving is the only way stock arrives · sale deducts the exact batches used · returns validated against the original invoice and remaining quantity ·
adjustments need permission + reason + audit · deactivation keeps history · duplicate barcode/batch/user rejected · money is `BigDecimal`/`DECIMAL(12,2)` ·
all validation is repeated on the server.

Pricing convention: selling prices are **tax-exclusive**; tax per medicine is added after discount.

---

## 5. Typical workflow to try (as in the synopsis)

1. **admin**: *Settings > Pharmacy Profile* → check name/GSTIN; *Users* → create accounts.
2. **manager**: *Purchases > New Purchase Order* → choose supplier, add medicines → *Save & confirm* → *Receive Stock*: enter batch number, mfg/expiry, quantity → stock appears in *Inventory > Batches*.
3. **staff**: *Sales > New Sale* → scan or search, add items, choose payment → *Complete sale*. The invoice opens; the batch with the earliest expiry was used.
4. Try to sell the demo *Amoxicillin* expired batch or more than is available → rejected.
5. **staff**: *Returns > Customer Returns* → enter the invoice number → submit. **manager** approves and picks *Restock / Quarantine / Dispose*.
6. **manager/admin**: *Reports* → export PDF/Excel. **admin**: *Activity Logs*.

`Documentation/User-Guide.md` has a step-by-step guide per role.

---

## 6. Project structure

```
PharmaStock/
├── pom.xml                         aggregator (lets IntelliJ open the root folder)
├── PharmaStock-Application/
│   ├── pom.xml  .env.example  README.md
│   └── src/
│       ├── main/java/com/pharmastock/
│       │   ├── config/      SecurityConfig, DataInitializer, ViewFormatter
│       │   ├── security/    UserDetails, success/failure handlers, CurrentUser
│       │   ├── controller/  web controllers  (+ api/ JSON endpoints, exception handlers)
│       │   ├── service/     business logic (Sales, Purchase, Return, Inventory, Notification, Report, Export, …)
│       │   ├── repository/  Spring Data JPA repositories
│       │   ├── entity/      JPA entities + enums
│       │   ├── dto/         forms, report data
│       │   ├── util/        FefoAllocator, BillCalculator, Money, BarcodeUtil (pure, unit-tested)
│       │   └── exception/
│       ├── main/resources/  application.properties, logback-spring.xml, db/sample_data.sql,
│       │                    templates/ (Thymeleaf), static/ (css, js, vendored Bootstrap/Chart.js/JsBarcode)
│       └── test/java/       JUnit 5 tests
├── Database/                pharmastock_db.sql, sample_data.sql, database_setup.txt
├── Documentation/           Project-Synopsis.pdf, Database-Design.md, User-Guide.md, Verification-Report.md
└── Screenshots/
```
All front-end libraries are vendored under `static/vendor`, so the UI works without internet access.

Notes on deviations from the synopsis (all deliberate, to keep the first release focused): service classes are concrete (no separate `impl` interfaces);
one role per user (so no `user_roles`/`permissions` tables - permissions are defined in code); the barcode is a unique column on `medicines`
(no separate `barcodes` table); a prescription upload/verification workflow is a future enhancement - billing only asks the pharmacist to confirm
prescription verification for Rx medicines. The software never authorises prescription-only sales by itself; follow applicable Indian drug-sale, GST and
data-protection rules before real deployment.

---

## 7. Tests

```bash
cd PharmaStock-Application
mvn test
```
`FefoAllocatorTest`, `BillCalculatorTest`, `BarcodeUtilTest`, `MoneyTest` cover FEFO selection (earliest expiry first, splitting, expired/empty batches never used),
discount/tax/rounding, pro-rata refunds and barcode check digits.

---

## 8. Troubleshooting

| Symptom | Fix |
|---|---|
| `Could not resolve placeholder 'DB_USERNAME'` | `.env` missing or not in the working directory - create it in `PharmaStock-Application/` or set environment variables. |
| `Access denied for user` / `Communications link failure` | Wrong DB credentials / MySQL not running / wrong `DB_HOST`/`DB_PORT`. |
| Port 8080 busy | Set `SERVER_PORT=8081` in `.env`. |
| Demo data not loaded | It only loads when the `users` table is empty and `SEED_DEMO_DATA=true`. Drop the database to start over. |
| IntelliJ shows red Lombok errors | Enable annotation processing (Settings > Build > Compiler > Annotation Processors) and the Lombok plugin (bundled in recent IntelliJ). |
| Wrong times shown | The driver uses the JVM time zone (`connectionTimeZone=LOCAL`); keep MySQL and the JVM in the same zone. |

---

## Verification status

See `Documentation/Verification-Report.md` for the full list. In short: the environment used to produce this project had **no access to Maven Central**, so
`mvn package` and a live Spring start-up could **not** be executed there. What *was* done: the SQL schema and demo data were executed on a real MariaDB 10.11
server (idempotent re-run, referential and ledger consistency checks); the business-logic classes were compiled with `javac` and their unit tests executed;
all 120+ Java sources were parsed with a Java 17 parser and checked for syntax, unresolved types and mismatched calls between project classes; every
Thymeleaf template was checked for balanced tags/expressions, existing fragments and existing properties; and the billing and purchase-form JavaScript were run in jsdom.
If your first `mvn` build reports a compile error, it will be small and local - please send it back and it can be fixed quickly.

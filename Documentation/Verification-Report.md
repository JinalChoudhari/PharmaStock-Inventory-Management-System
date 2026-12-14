# Verification Report

This report states exactly what was checked while producing the project, and what could **not** be checked.

## Could not be done in the build environment
The sandbox used to create this project could not reach Maven Central (outbound access was limited to a short allow-list), so Spring Boot, Hibernate,
Thymeleaf etc. could not be downloaded. Consequently:

| Not executed | Consequence |
|---|---|
| `mvn clean package` / compilation against Spring, JPA, Lombok, POI, OpenPDF | A small compile error (typo, wrong import for an external library) is still possible. |
| Starting the Spring context against MySQL | Mapping / wiring problems would only show on first start. |
| Rendering Thymeleaf pages in a browser | Template runtime errors would only show when a page is opened. |
| Testing against MySQL 8 itself | SQL was run on **MariaDB 10.11** (same syntax subset). |

## What was verified

1. **Database** (real MariaDB 10.11 server)
   * `pharmastock_db.sql` runs cleanly, and runs a second time without errors or data loss (idempotent). It is generated from the JPA entities, so names match the code.
   * `sample_data.sql` loads into the empty schema: 4 users, 26 medicines, 28 batches, 14 sales (40 lines), 73 ledger rows, 7 purchase orders, 3 returns, 19 payments.
   * Consistency queries returned 0 violations for: batch saleable quantity = last ledger balance; invoice total = sum of its lines; no negative quantities;
     received = sold + on hand + quarantined + damaged + returned (one intentional difference: the unit reserved by the pending return). The expired Amoxicillin batch
     (still holding stock) exists on purpose to demonstrate the "blocked from sale" rule.
2. **Business logic** - `FefoAllocator`, `BillCalculator`, `Money`, `BarcodeUtil` are plain Java; they were compiled with `javac` and their JUnit tests executed with a small
   JUnit shim: 13 / 13 passed (FEFO order, splitting, expired/empty batches, discount-then-tax rounding, pro-rata refunds, EAN-13 check digit).
3. **Static analysis of all Java sources** (tree-sitter Java 17 parser): no syntax errors; every type name resolves to an import/same package/`java.lang`; every call from one
   project class to another project method exists with a matching argument count (this found and fixed one real bug: a missing argument in `ReturnService`); no duplicate
   local variables or lambda-parameter shadowing. External-library API usage was reviewed manually (this found and fixed one real bug in `DataInitializer`).
4. **Thymeleaf templates (51)** - tags balanced, `${}`/`*{}` expressions balanced, every referenced fragment exists, every `.property` used in an expression exists on a project class.
5. **JavaScript** - `billing.js` and `purchase-form.js` executed in jsdom with a stubbed `fetch`: search → add → quantity → totals (matches server rounding) → discount limit warning →
   correct JSON payload and CSRF header; purchase rows re-indexed contiguously for Spring binding.

## Recommended first run
```bash
cd PharmaStock-Application
cp .env.example .env      # set DB_USERNAME / DB_PASSWORD
mvn clean package         # compiles, runs the unit tests
mvn spring-boot:run
```
If anything fails, the error will name a file and line; those fixes are normally one-liners.

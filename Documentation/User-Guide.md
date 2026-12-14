# PharmaStock - User Guide

Sign in at `http://localhost:8080`. The sidebar shows only the modules your role may use. The bell (top right) shows unread alerts;
click one to jump to the related page. Use **My account** (user menu) to change your password.

## Pharmacy Staff

**Check availability** - *Medicines > Medicine List*: search by name, generic name, brand, code or barcode. The *Stock* column shows saleable (non-expired) units;
red = out of stock, orange = low. Open a medicine to see batches and expiry dates.

**Register a customer** - *Customers > Register customer* (or "Quick register" on the billing screen).

**Bill a sale** - *Sales > New Sale*
1. Type 2+ letters or scan a barcode (the scanner "types" the code and presses Enter) and pick the medicine; repeat for each item.
2. Adjust quantities. Red quantity = more than available. Expired, quarantined or damaged stock is never offered.
3. Optionally search/select the customer; choose the payment method; enter a discount (your limit is shown, default 5 %).
4. If a prescription-only (Rx) medicine is in the bill, tick *Prescription verified* after checking the prescription.
5. *Complete sale & generate invoice*. The system picks batches by **FEFO** (earliest expiry first, splitting across batches if needed) and deducts stock in the same transaction.
6. Print the invoice or open the PDF. *Sales > Sales History* lists your invoices.

**Customer return** - *Returns > Customer Returns*, enter the invoice number, enter the quantities coming back and the reason, submit.
A manager inspects the goods and approves; stock and refund are only updated at that point. You can follow the status on the return page.

## Pharmacy Manager (everything above, plus)

**Purchasing** - *Purchases > New Purchase Order*: choose supplier, add medicines (price and tax default from the catalogue), *Save as draft* or *Save & confirm*.
Confirming does **not** change stock.

**Receiving stock** - open the pending order > *Receive stock*. Count the goods, then per item enter quantity received, **batch number, manufacturing and expiry date**
and selling price. *Confirm receipt* creates (or tops up) the batch and increases saleable stock. Partial deliveries are supported (status *Partially Received*).
Record supplier payments on the order page.

**Medicines & categories** - add/edit/deactivate; *Import Excel* (download the template first); *Export*; *Barcode labels* prints Code-128 labels.

**Batches & adjustments** - *Inventory > Batches* (filter: near expiry / expired / quarantined). *Inventory > Adjustments* records damaged goods, expired write-offs,
quarantine/release, disposal and corrections - a reason is mandatory and every adjustment is logged and notified.

**Returns** - approve/reject customer returns and choose the inspection outcome per item: *Restock* (only if intact and in date), *Quarantine* or *Dispose*.
*Supplier Returns* returns damaged/expired/unwanted batches and records the supplier credit.

**Alerts** - *Alerts > Low Stock / Expiry*; the system also notifies you automatically (hourly scan and after each transaction).

**Reports** - sales and inventory reports with filters, print, PDF and Excel export.

## Administrator (everything above, plus)

* **Users** - create users, assign roles, activate/deactivate (ends their sessions), reset passwords. You cannot deactivate yourself or the last active admin.
* **Settings** - *Pharmacy Profile* (printed on invoices), *System Settings* (invoice/PO prefixes, expiry alert days, default reorder level, discount limits).
* **Reports** - also purchase, supplier payment and stock-valuation reports.
* **Activity Logs** - who did what, when and from which IP (logins, sales, receipts, adjustments, returns, user changes).
* **API docs** - `/swagger-ui.html`.

## Rules to remember
* Expired batches cannot be sold; stock never goes negative.
* Orders never create stock - only verified receipts do.
* Invoices and purchases are never deleted - cancel or reverse them (managers/admins), and the reversal is logged.
* Returned medicine is never automatically saleable.

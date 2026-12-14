/* PharmaStock - purchase order form with dynamic item rows. */
(function () {
  'use strict';
  var body = document.getElementById('itemRows');
  var optionsHtml = document.getElementById('medOptions').innerHTML;
  var existing = window.PO_EXISTING_ITEMS || [];

  function round2(x) { return Math.round((x + Number.EPSILON) * 100) / 100; }

  function addRow(item) {
    var tr = document.createElement('tr');
    tr.innerHTML =
      '<td><select class="form-select form-select-sm" data-f="medicineId" required>' + optionsHtml + '</select></td>' +
      '<td><input type="number" min="1" class="form-control form-control-sm" data-f="quantity" required style="width:90px"></td>' +
      '<td><input type="number" min="0" step="0.01" class="form-control form-control-sm" data-f="unitPrice" required style="width:110px"></td>' +
      '<td><input type="number" min="0" max="100" step="0.01" class="form-control form-control-sm" data-f="discountPercent" value="0" style="width:90px"></td>' +
      '<td><input type="number" min="0" max="100" step="0.01" class="form-control form-control-sm" data-f="taxRate" value="0" style="width:90px"></td>' +
      '<td class="text-end line-total">0.00</td>' +
      '<td><button type="button" class="btn btn-sm btn-outline-danger" data-del><i class="bi bi-x-lg"></i></button></td>';
    body.appendChild(tr);
    var sel = tr.querySelector('[data-f=medicineId]');
    if (item) {
      sel.value = item.medicineId;
      tr.querySelector('[data-f=quantity]').value = item.quantity;
      tr.querySelector('[data-f=unitPrice]').value = item.unitPrice;
      tr.querySelector('[data-f=discountPercent]').value = item.discountPercent;
      tr.querySelector('[data-f=taxRate]').value = item.taxRate;
    } else {
      sel.selectedIndex = 0;
      applyDefaults(tr);
    }
    recalc();
  }

  function applyDefaults(tr) {
    var opt = tr.querySelector('[data-f=medicineId]').selectedOptions[0];
    if (!opt || !opt.value) return;
    tr.querySelector('[data-f=unitPrice]').value = opt.getAttribute('data-cost') || 0;
    tr.querySelector('[data-f=taxRate]').value = opt.getAttribute('data-tax') || 0;
    if (!tr.querySelector('[data-f=quantity]').value) tr.querySelector('[data-f=quantity]').value = 10;
  }

  function recalc() {
    var sub = 0, disc = 0, tax = 0, total = 0;
    body.querySelectorAll('tr').forEach(function (tr) {
      var q = parseFloat(tr.querySelector('[data-f=quantity]').value) || 0;
      var p = parseFloat(tr.querySelector('[data-f=unitPrice]').value) || 0;
      var d = parseFloat(tr.querySelector('[data-f=discountPercent]').value) || 0;
      var t = parseFloat(tr.querySelector('[data-f=taxRate]').value) || 0;
      var gross = round2(q * p), dsc = round2(gross * d / 100), net = gross - dsc, tx = round2(net * t / 100);
      tr.querySelector('.line-total').textContent = (net + tx).toFixed(2);
      sub += gross; disc += dsc; tax += tx; total += net + tx;
    });
    document.getElementById('pSub').textContent = sub.toFixed(2);
    document.getElementById('pDisc').textContent = disc.toFixed(2);
    document.getElementById('pTax').textContent = tax.toFixed(2);
    document.getElementById('pTotal').textContent = total.toFixed(2);
  }

  body.addEventListener('input', recalc);
  body.addEventListener('change', function (e) {
    if (e.target.getAttribute('data-f') === 'medicineId') {
      var tr = e.target.closest('tr');
      tr.querySelector('[data-f=quantity]').value = '';
      applyDefaults(tr);
      recalc();
    }
  });
  body.addEventListener('click', function (e) {
    if (e.target.closest('[data-del]')) { e.target.closest('tr').remove(); recalc(); }
  });
  document.getElementById('addRow').addEventListener('click', function () { addRow(null); });

  document.getElementById('poForm').addEventListener('submit', function (e) {
    var rows = body.querySelectorAll('tr');
    if (!rows.length) { e.preventDefault(); alert('Add at least one medicine.'); return; }
    rows.forEach(function (tr, i) {   // re-index so Spring binds items[0], items[1] ... without gaps
      tr.querySelectorAll('[data-f]').forEach(function (el) { el.name = 'items[' + i + '].' + el.getAttribute('data-f'); });
    });
    var btn = e.submitter;
    document.getElementById('confirmFlag').value = btn && btn.value === 'confirm' ? 'true' : 'false';
  });

  if (existing.length) existing.forEach(addRow); else addRow(null);
})();

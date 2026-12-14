/* PharmaStock - billing screen. Totals shown here are a preview; the server recalculates everything. */
(function () {
  'use strict';
  var cfg = window.BILLING_CONFIG || { maxDiscount: 0 };
  var cart = [];
  var customer = null;

  var $ = function (id) { return document.getElementById(id); };
  var medSearch = $('medSearch'), medResults = $('medResults'), cartBody = $('cartBody');
  var custSearch = $('custSearch'), custResults = $('custResults');
  var debounceMed, debounceCust;

  function round2(x) { return Math.round((x + Number.EPSILON) * 100) / 100; }

  function showError(msg) {
    var box = $('billError');
    if (!msg) { box.classList.add('d-none'); return; }
    box.textContent = msg;
    box.classList.remove('d-none');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  // ---------- medicine search ----------
  function renderMedResults(list) {
    if (!list.length) { medResults.innerHTML = '<div class="item disabled">No matching medicine</div>'; medResults.classList.remove('d-none'); return; }
    medResults.innerHTML = list.map(function (m, i) {
      var out = m.stock <= 0;
      return '<div class="item' + (out ? ' disabled' : '') + '" data-idx="' + i + '">' +
        '<div><strong>' + PS.esc(m.name) + '</strong> <small class="text-muted">' + PS.esc(m.strength) + ' ' + PS.esc(m.form) + '</small>' +
        (m.rx ? ' <span class="badge badge-soft-orange">Rx</span>' : '') +
        '<div class="small text-muted">' + PS.esc(m.generic) + (m.nextExpiry ? ' &middot; next expiry ' + PS.esc(m.nextExpiry) : '') + '</div></div>' +
        '<div class="text-end"><div>' + PS.money(m.price) + '</div><small class="' + (out ? 'text-danger' : 'text-success') + '">' + (out ? 'Out of stock' : m.stock + ' in stock') + '</small></div></div>';
    }).join('');
    medResults.classList.remove('d-none');
    medResults._data = list;
  }

  function searchMedicines(q) {
    fetch('/api/medicines/search?q=' + encodeURIComponent(q), { credentials: 'same-origin' })
      .then(function (r) { return r.json(); })
      .then(renderMedResults)
      .catch(function () { showError('Could not search medicines. Please try again.'); });
  }

  medSearch.addEventListener('input', function () {
    clearTimeout(debounceMed);
    var q = medSearch.value.trim();
    if (q.length < 2) { medResults.classList.add('d-none'); return; }
    debounceMed = setTimeout(function () { searchMedicines(q); }, 220);
  });

  medSearch.addEventListener('keydown', function (e) {
    if (e.key !== 'Enter') return;
    e.preventDefault();
    var q = medSearch.value.trim();
    if (!q) return;
    if (/^[0-9]{8,14}$/.test(q)) {           // keyboard-style USB barcode scanner ends with Enter
      fetch('/api/medicines/barcode/' + encodeURIComponent(q), { credentials: 'same-origin' })
        .then(function (r) { if (!r.ok) throw new Error('Barcode not found'); return r.json(); })
        .then(function (m) { addToCart(m); medSearch.value = ''; medResults.classList.add('d-none'); })
        .catch(function (err) { showError(err.message); medSearch.select(); });
    } else if (medResults._data && medResults._data.length) {
      addToCart(medResults._data[0]);
    }
  });

  medResults.addEventListener('click', function (e) {
    var item = e.target.closest('.item');
    if (!item || item.classList.contains('disabled')) return;
    addToCart(medResults._data[parseInt(item.getAttribute('data-idx'), 10)]);
  });

  document.addEventListener('click', function (e) {
    if (!e.target.closest('#medResults') && e.target !== medSearch) medResults.classList.add('d-none');
    if (!e.target.closest('#custResults') && e.target !== custSearch) custResults.classList.add('d-none');
  });

  // ---------- cart ----------
  function addToCart(m) {
    showError('');
    if (m.stock <= 0) { showError(m.name + ' is out of stock (expired, quarantined or damaged units cannot be sold).'); return; }
    var existing = cart.find(function (c) { return c.id === m.id; });
    if (existing) { existing.qty += 1; }
    else { cart.push({ id: m.id, name: m.name, strength: m.strength, price: Number(m.price), tax: Number(m.taxRate), stock: m.stock, rx: m.rx, qty: 1 }); }
    medSearch.value = '';
    medResults.classList.add('d-none');
    render();
    medSearch.focus();
  }

  function render() {
    if (!cart.length) {
      cartBody.innerHTML = '<tr><td colspan="7" class="empty"><i class="bi bi-cart3"></i>Search or scan a medicine to start the bill</td></tr>';
    } else {
      cartBody.innerHTML = cart.map(function (c, i) {
        var over = c.qty > c.stock;
        return '<tr><td>' + (i + 1) + '</td><td><strong>' + PS.esc(c.name) + '</strong> <small class="text-muted">' + PS.esc(c.strength) + '</small>' +
          (c.rx ? ' <span class="badge badge-soft-orange">Rx</span>' : '') + '</td>' +
          '<td class="text-end">' + PS.money(c.price) + '</td>' +
          '<td><input type="number" min="1" class="form-control form-control-sm qty-input' + (over ? ' is-invalid' : '') + '" value="' + c.qty + '" data-i="' + i + '">' +
          '<small class="' + (over ? 'text-danger' : 'text-muted') + '">' + c.stock + ' available</small></td>' +
          '<td class="text-end">' + c.tax + '%</td>' +
          '<td class="text-end">' + PS.money(round2(c.price * c.qty)) + '</td>' +
          '<td><button type="button" class="btn btn-sm btn-outline-danger" data-remove="' + i + '"><i class="bi bi-x-lg"></i></button></td></tr>';
      }).join('');
    }
    totals();
  }

  cartBody.addEventListener('input', function (e) {
    if (!e.target.classList.contains('qty-input')) return;
    var i = parseInt(e.target.getAttribute('data-i'), 10);
    var v = parseInt(e.target.value, 10);
    cart[i].qty = isNaN(v) || v < 1 ? 1 : v;
    totals();
    e.target.classList.toggle('is-invalid', cart[i].qty > cart[i].stock);
  });
  cartBody.addEventListener('change', function () { render(); });
  cartBody.addEventListener('click', function (e) {
    var b = e.target.closest('[data-remove]');
    if (!b) return;
    cart.splice(parseInt(b.getAttribute('data-remove'), 10), 1);
    render();
  });

  function discountPct() {
    var d = parseFloat($('discount').value);
    return isNaN(d) || d < 0 ? 0 : d;
  }

  function totals() {
    var d = discountPct(), sub = 0, disc = 0, tax = 0, total = 0;
    cart.forEach(function (c) {
      var gross = round2(c.price * c.qty), dsc = round2(gross * d / 100), net = gross - dsc, t = round2(net * c.tax / 100);
      sub += gross; disc += dsc; tax += t; total += net + t;
    });
    $('tSub').textContent = PS.money(sub);
    $('tDisc').textContent = '- ' + PS.money(disc);
    $('tTax').textContent = PS.money(tax);
    $('tGrand').textContent = PS.money(total);
    $('rxBox').classList.toggle('d-none', !cart.some(function (c) { return c.rx; }));
    $('discWarn').classList.toggle('d-none', d <= cfg.maxDiscount);
    $('submitBill').disabled = !cart.length;
  }
  $('discount').addEventListener('input', totals);

  // ---------- customer ----------
  function setCustomer(c) {
    customer = c;
    $('custSelected').innerHTML = c ? '<i class="bi bi-person-check"></i> ' + PS.esc(c.name) + ' <small>' + PS.esc(c.phone) + '</small> <a href="#" id="clearCust" class="ms-2 text-danger">remove</a>' : 'Walk-in customer';
    var clear = $('clearCust');
    if (clear) clear.addEventListener('click', function (e) { e.preventDefault(); setCustomer(null); });
  }

  custSearch.addEventListener('input', function () {
    clearTimeout(debounceCust);
    var q = custSearch.value.trim();
    if (q.length < 2) { custResults.classList.add('d-none'); return; }
    debounceCust = setTimeout(function () {
      fetch('/api/customers/search?q=' + encodeURIComponent(q), { credentials: 'same-origin' })
        .then(function (r) { return r.json(); })
        .then(function (list) {
          custResults._data = list;
          custResults.innerHTML = list.length ? list.map(function (c, i) {
            return '<div class="item" data-idx="' + i + '"><div><strong>' + PS.esc(c.name) + '</strong></div><small class="text-muted">' + PS.esc(c.phone) + '</small></div>';
          }).join('') : '<div class="item disabled">No customer found - use quick register below</div>';
          custResults.classList.remove('d-none');
        });
    }, 250);
  });
  custResults.addEventListener('click', function (e) {
    var item = e.target.closest('.item');
    if (!item || item.classList.contains('disabled')) return;
    setCustomer(custResults._data[parseInt(item.getAttribute('data-idx'), 10)]);
    custSearch.value = '';
    custResults.classList.add('d-none');
  });

  $('quickAddBtn').addEventListener('click', function () {
    var name = $('qcName').value.trim(), phone = $('qcPhone').value.trim();
    if (!name || !phone) { showError('Enter the customer name and phone to register.'); return; }
    var csrf = PS.csrf(), headers = { 'Content-Type': 'application/json' };
    headers[csrf.header] = csrf.token;
    fetch('/api/customers', { method: 'POST', headers: headers, credentials: 'same-origin', body: JSON.stringify({ name: name, phone: phone }) })
      .then(function (r) { return r.json().then(function (d) { if (!r.ok) throw new Error(d.error || 'Could not register customer'); return d; }); })
      .then(function (c) { setCustomer(c); $('qcName').value = ''; $('qcPhone').value = ''; showError(''); bootstrap.Collapse.getOrCreateInstance($('quickAdd'), { toggle: false }).hide(); })
      .catch(function (err) { showError(err.message); });
  });

  // ---------- submit ----------
  $('submitBill').addEventListener('click', function () {
    showError('');
    if (!cart.length) return;
    if (cart.some(function (c) { return c.rx; }) && !$('rxVerified').checked) { showError('Confirm that the prescription has been verified for prescription-only medicines.'); return; }
    var body = {
      customerId: customer ? customer.id : null,
      discountPercent: discountPct(),
      paymentMethod: $('payMethod').value,
      notes: $('notes').value,
      prescriptionVerified: $('rxVerified').checked,
      lines: cart.map(function (c) { return { medicineId: c.id, quantity: c.qty }; })
    };
    var csrf = PS.csrf(), headers = { 'Content-Type': 'application/json' };
    headers[csrf.header] = csrf.token;
    var btn = $('submitBill');
    btn.disabled = true;
    btn.innerHTML = '<span class="spinner-border spinner-border-sm"></span> Processing...';
    fetch('/api/sales', { method: 'POST', headers: headers, credentials: 'same-origin', body: JSON.stringify(body) })
      .then(function (r) { return r.json().then(function (d) { if (!r.ok) throw new Error(d.error || 'Sale could not be completed'); return d; }); })
      .then(function (d) { window.location.href = d.redirect; })
      .catch(function (err) {
        showError(err.message);
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-receipt"></i> Complete sale &amp; generate invoice';
      });
  });

  render();
  setCustomer(null);
  medSearch.focus();
})();

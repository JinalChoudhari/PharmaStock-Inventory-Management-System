/* PharmaStock - shared UI helpers */
(function () {
  'use strict';

  window.PS = {
    csrf: function () {
      var t = document.querySelector('meta[name="_csrf"]');
      var h = document.querySelector('meta[name="_csrf_header"]');
      return { token: t ? t.content : '', header: h ? h.content : 'X-CSRF-TOKEN' };
    },
    money: function (n) {
      return '\u20B9' + Number(n || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    },
    esc: function (s) {
      return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
        return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
      });
    }
  };

  document.addEventListener('DOMContentLoaded', function () {
    // mobile sidebar
    var toggle = document.getElementById('sidebarToggle');
    if (toggle) toggle.addEventListener('click', function () { document.body.classList.toggle('sidebar-open'); });
    document.addEventListener('click', function (e) {
      if (document.body.classList.contains('sidebar-open') && !e.target.closest('.ps-sidebar') && !e.target.closest('#sidebarToggle')) {
        document.body.classList.remove('sidebar-open');
      }
    });

    // confirm dialogs on forms: <form data-confirm="Are you sure?">
    document.addEventListener('submit', function (e) {
      var msg = e.target.getAttribute && e.target.getAttribute('data-confirm');
      if (msg && !window.confirm(msg)) e.preventDefault();
    });

    // live table filter: <input data-filter="#tableId">
    document.querySelectorAll('input[data-filter]').forEach(function (input) {
      input.addEventListener('input', function () {
        var needle = input.value.trim().toLowerCase();
        document.querySelectorAll(input.getAttribute('data-filter') + ' tbody tr').forEach(function (tr) {
          tr.style.display = tr.textContent.toLowerCase().indexOf(needle) === -1 ? 'none' : '';
        });
      });
    });

    // print buttons
    document.querySelectorAll('[data-print]').forEach(function (b) {
      b.addEventListener('click', function () { window.print(); });
    });

    // auto-hide success banners
    document.querySelectorAll('.alert-success[data-autohide]').forEach(function (a) {
      setTimeout(function () { a.classList.add('d-none'); }, 6000);
    });
  });
})();

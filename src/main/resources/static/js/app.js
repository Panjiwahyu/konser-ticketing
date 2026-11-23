/* Perilaku halaman: judul besar yang menyesuaikan lebar, menu, pilihan tiket, dan pilihan kursi.
   Tanpa pustaka luar. Semua fitur tetap bekerja sebagai tautan/form biasa bila skrip ini gagal dimuat. */
(function () {
  'use strict';

  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
  var rupiah = function (n) { return 'Rp ' + Math.round(n).toLocaleString('id-ID'); };

  /* judul besar (.fit): ukuran huruf mengikuti lebar kotak, dibatasi data-max */
  function fit() {
    $$('.fit').forEach(function (el) {
      var box = el.parentElement;
      if (!box) return;
      var max = +el.getAttribute('data-max') || 300;
      el.style.fontSize = '100px';
      var cw = box.clientWidth, w = el.getBoundingClientRect().width;
      if (cw && w) el.style.fontSize = Math.min(max, Math.floor(100 * cw / w * 0.985)) + 'px';
    });
  }
  window.addEventListener('resize', function () { requestAnimationFrame(fit); });
  if (document.fonts && document.fonts.ready) document.fonts.ready.then(fit);

  /* menu layar penuh */
  function menu(buka) {
    var ov = $('#menu-overlay');
    if (!ov) return;
    ov.hidden = !buka;
    var tombol = $('[data-menu=buka]');
    if (tombol) tombol.setAttribute('aria-expanded', buka ? 'true' : 'false');
    document.body.style.overflow = buka ? 'hidden' : '';
    if (buka) { var x = $('[data-menu=tutup]'); if (x) x.focus(); } else if (tombol) { tombol.focus(); }
  }
  document.addEventListener('click', function (e) {
    var t = e.target.closest('[data-menu]');
    if (t) menu(t.getAttribute('data-menu') === 'buka');
  });
  document.addEventListener('keydown', function (e) {
    var ov = $('#menu-overlay');
    if (e.key === 'Escape' && ov && !ov.hidden) menu(false);
  });

  /* halaman detail konser: pilih kategori, jumlah, subtotal, lalu menuju pilih kursi */
  function beli(root) {
    var maks = +root.getAttribute('data-maks') || 6;
    var qty = 1;
    var qtyOut = $('[data-out=qty]', root), subOut = $('[data-out=subtotal]', root);
    var minus = $('[data-qty="-1"]', root), plus = $('[data-qty="1"]', root);
    var link = $('[data-aksi=kursi]', root);

    function terpilih() { return $('input[name=tiket]:checked', root); }
    function batas() {
      var r = terpilih();
      return r ? Math.max(1, Math.min(maks, +r.getAttribute('data-sisa'))) : 1;
    }
    function segarkan() {
      var r = terpilih();
      qty = Math.min(Math.max(1, qty), batas());
      qtyOut.textContent = qty;
      minus.disabled = qty <= 1;
      plus.disabled = qty >= batas();
      subOut.textContent = r ? rupiah(+r.getAttribute('data-harga') * qty) : rupiah(0);
      if (r) {
        link.setAttribute('href', r.getAttribute('data-url') + '?jumlah=' + qty);
        link.removeAttribute('aria-disabled');
      } else {
        link.setAttribute('href', '#');
        link.setAttribute('aria-disabled', 'true');
      }
    }
    root.addEventListener('change', function (e) { if (e.target.name === 'tiket') segarkan(); });
    root.addEventListener('click', function (e) {
      var b = e.target.closest('[data-qty]');
      if (b && !b.disabled) { qty += +b.getAttribute('data-qty'); segarkan(); }
    });
    segarkan();
  }

  /* halaman pilih kursi: batasi jumlah kursi dan tampilkan hitungan */
  function kursi(form) {
    var jumlah = +form.getAttribute('data-jumlah') || 0;       // 0 = bebas sampai batas maksimum
    var maks = +form.getAttribute('data-maks') || 6;
    var target = jumlah > 0 ? jumlah : maks;
    var boxes = $$('input[name=kursi]', form);
    var dipilih = $('[data-out=dipilih]', form), tgt = $('[data-out=target]', form);
    var kirim = $('[data-submit]', form), petunjuk = $('[data-out=petunjuk]', form);
    if (tgt) tgt.textContent = jumlah > 0 ? ' / ' + jumlah : '';

    function segarkan() {
      var n = boxes.filter(function (b) { return b.checked; }).length;
      dipilih.textContent = n;
      boxes.forEach(function (b) {
        if (!b.checked && !b.hasAttribute('data-habis')) b.disabled = n >= target;
        else if (!b.checked) b.disabled = true;
      });
      var cukup = jumlah > 0 ? n === jumlah : n >= 1;
      kirim.disabled = !cukup;
      if (petunjuk && jumlah > 0) {
        petunjuk.textContent = cukup ? 'Kursi akan ditahan selama batas waktu pembayaran.'
          : 'Pilih ' + (jumlah - n) + ' kursi lagi untuk melanjutkan.';
      }
    }
    boxes.forEach(function (b) { if (b.disabled) b.setAttribute('data-habis', '1'); });
    form.addEventListener('change', segarkan);
    segarkan();
  }

  document.addEventListener('DOMContentLoaded', function () {
    fit();
    $$('[data-beli]').forEach(beli);
    $$('[data-kursi]').forEach(kursi);
  });
})();

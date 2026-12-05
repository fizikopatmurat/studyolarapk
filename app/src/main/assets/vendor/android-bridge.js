'use strict';
/* =====================================================================
   Android WebView Köprüsü (İndirilenler'e parça parça kayıt, tam ekran,
   ekranı açık tutma ve ana menüye güvenli dönüş)
   ===================================================================== */
(function () {
  const CHUNK_SIZE = 512 * 1024; // 512 KB — büyük videolarda bellek taşmasını önler

  function bytesToBase64(bytes) {
    let bin = '';
    const step = 0x8000;
    for (let i = 0; i < bytes.length; i += step) {
      bin += String.fromCharCode.apply(null, bytes.subarray(i, i + step));
    }
    return btoa(bin);
  }

  function nextTick() {
    return new Promise(r => setTimeout(r, 0));
  }

  window.__androidSaveBlob = async function (blob, fileName, onProgress) {
    const B = window.AndroidBridge;
    if (!B) return null;

    const safeName = (fileName || 'kayit.bin').replace(/[\\/:*?"<>|]/g, '').trim() || 'kayit.bin';
    const mime = blob.type || (safeName.endsWith('.mp4') ? 'video/mp4' : safeName.endsWith('.webm') ? 'video/webm' : safeName.endsWith('.txt') ? 'text/plain' : 'application/octet-stream');

    const token = B.beginSave(safeName, mime);
    if (!token) throw new Error('Dosya oluşturulamadı');

    try {
      const total = blob.size;
      let offset = 0;
      while (offset < total) {
        const end = Math.min(total, offset + CHUNK_SIZE);
        const buf = await blob.slice(offset, end).arrayBuffer();
        const ok = B.writeChunk(token, bytesToBase64(new Uint8Array(buf)));
        if (!ok) throw new Error('Diske yazma hatası');
        offset = end;
        if (onProgress) onProgress(total > 0 ? Math.round((offset / total) * 100) : 100);
        await nextTick();
      }
      const savedName = B.finishSave(token);
      if (!savedName) throw new Error('Kayıt tamamlanamadı');
      return savedName;
    } catch (err) {
      try { B.abortSave(token); } catch (_) { }
      throw err;
    }
  };

  window.__androidKeepScreenOn = function (on) {
    try {
      if (window.AndroidBridge && window.AndroidBridge.setKeepScreenOn) {
        window.AndroidBridge.setKeepScreenOn(!!on);
      }
    } catch (_) { }
  };

  window.__androidToggleFullscreen = function () {
    if (window.AndroidBridge && window.AndroidBridge.toggleFullscreen) {
      return !!window.AndroidBridge.toggleFullscreen();
    }
    return null;
  };
})();

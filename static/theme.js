'use strict';
(() => {
  const system = window.matchMedia('(prefers-color-scheme: dark)');
  const android = /(?:^|; *)qsobook-android=1(?:;|$)/.test(document.cookie);
  let preference = 'system';
  try {
    const saved = android
      ? /(?:^|; *)qsobook-theme=(light|dark)(?:;|$)/.exec(document.cookie)?.[1]
      : localStorage.getItem('qsobook-theme');
    if (['light', 'dark'].includes(saved)) preference = saved;
  } catch (_) { /* The theme still works when browser storage is unavailable. */ }
  const apply = () => {
    document.documentElement.dataset.theme = preference === 'system'
      ? (system.matches ? 'dark' : 'light') : preference;
  };
  apply();
  system.addEventListener('change', apply);
  document.addEventListener('DOMContentLoaded', () => {
    const picker = document.getElementById('theme');
    picker.value = preference;
    picker.parentElement.hidden = false;
    picker.addEventListener('change', () => {
      preference = ['light', 'dark'].includes(picker.value) ? picker.value : 'system';
      apply();
      try {
        if (android) {
          document.cookie = 'qsobook-theme=' + preference + '; Path=/; Max-Age=31536000; SameSite=Strict';
        } else {
          localStorage.setItem('qsobook-theme', preference);
        }
      } catch (_) { /* Optional storage. */ }
    });
  });
})();

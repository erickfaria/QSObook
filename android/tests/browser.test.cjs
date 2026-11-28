const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

const readAsset = filename => fs.readFileSync(path.join(__dirname, '../../static', filename), 'utf8');

test('Android data downloads pass the existing form to the native file export', () => {
  let submit;
  let prompt;
  const fields = {csrf: 'test-token', name: 'pre-restore-demo.db'};
  const form = {
    action: 'http://127.0.0.1:8080/data/recovery',
    getAttribute: name => name === 'data-download' ? 'true' : null,
    addEventListener: (type, callback) => { if (type === 'submit') submit = callback; }
  };
  vm.runInNewContext(readAsset('locale.js') + readAsset('app.js'), {
    URL,
    FormData: class {
      get(name) { return fields[name]; }
    },
    window: {
      addEventListener() {},
      prompt(message, value) { prompt = {message, form: JSON.parse(value)}; }
    },
    document: {
      cookie: 'qsobook-language=en; qsobook-android=1',
      documentElement: {dataset: {}},
      querySelectorAll: selector => selector === 'form[method="post"]' ? [form] : []
    }
  });
  let prevented = false;
  submit({preventDefault() { prevented = true; }});
  assert.equal(prevented, true);
  assert.deepEqual(prompt, {
    message: 'qsobook:download',
    form: {path: '/data/recovery', csrf: 'test-token', name: 'pre-restore-demo.db'}
  });
});

test('Android restores the chosen theme when its loopback port changes', () => {
  const cookies = {'qsobook-android': '1'};
  function openTheme(port) {
    const root = {dataset: {}};
    let onReady;
    let onChange;
    const picker = {parentElement: {}, addEventListener(_, callback) { onChange = callback; }};
    vm.runInNewContext(readAsset('theme.js'), {
      window: {
        location: {port},
        matchMedia: () => ({matches: true, addEventListener() {}})
      },
      document: {
        documentElement: root,
        addEventListener(_, callback) { onReady = callback; },
        getElementById: () => picker,
        get cookie() { return Object.entries(cookies).map(([key, value]) => key + '=' + value).join('; '); },
        set cookie(value) {
          const [key, setting] = value.split(';')[0].split('=');
          cookies[key] = setting;
        }
      }
    });
    onReady();
    return {root, change(value) { picker.value = value; onChange(); }};
  }
  openTheme('8080').change('light');
  const restarted = openTheme('8081');
  assert.equal(restarted.root.dataset.theme, 'light');
  restarted.change('system');
  assert.equal(openTheme('8082').root.dataset.theme, 'dark');
});

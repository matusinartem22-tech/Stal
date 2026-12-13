const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

const root = path.resolve(__dirname, '..');
const pages = [
  ['Главная страница', path.join(root, 'app/src/main/assets/index.html')],
  ['Тренажёр ЧС', path.join(root, 'app/src/main/assets/safe-training.html')]
];
let failed = false;
for (const [label, file] of pages) {
  const html = fs.readFileSync(file, 'utf8');
  const scripts = [...html.matchAll(/<script(?![^>]*\bsrc=)[^>]*>([\s\S]*?)<\/script>/gi)];
  for (let i = 0; i < scripts.length; i++) {
    try { new vm.Script(scripts[i][1], { filename: file + ':inline-script-' + (i + 1) }); }
    catch (error) { failed = true; console.error('JS syntax error:', label, error.message); }
  }
  const buttons = [...html.matchAll(/<button\b([^>]*)>/gi)].map(match => match[1]);
  for (const attrs of buttons) {
    const id = (attrs.match(/\bid=["']([^"']+)["']/i) || [])[1];
    const page = (attrs.match(/\bdata-page=["']([^"']+)["']/i) || [])[1];
    const dynamicFacility = /\bdata-fac=/.test(attrs) && html.includes("querySelectorAll('[data-fac]')");
    if (!id && !page && !dynamicFacility) { failed = true; console.error('Button without id/data-page/known dynamic handler:', label, attrs); continue; }
    if (dynamicFacility) continue;
    if (id && !new RegExp("(?:\\$\\(\\s*['\\\"]" + id + "['\\\"]\\s*\\)|getElementById\\(\\s*['\\\"]" + id + "['\\\"]\\s*\\))\\s*\\.onclick").test(html)) {
      failed = true; console.error('Button has no direct onclick handler:', label, id);
    }
  }
  console.log(label + ': ' + scripts.length + ' inline script(s), ' + buttons.length + ' button(s) checked.');
}
if (failed) process.exit(1);
console.log('Static checks passed. This checks JavaScript syntax and button-handler wiring, not live map/network/device permissions.');

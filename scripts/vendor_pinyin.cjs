const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '..');
const files = [
  ['node_modules/pinyin-pro/dist/index.js', 'app/src/main/assets/reader/vendor/pinyin-pro-3.29.5.js'],
  ['node_modules/pinyin-pro/LICENSE', 'app/src/main/assets/reader/vendor/pinyin-pro-LICENSE.txt'],
];
for (const [from, to] of files) {
  const content = fs.readFileSync(path.join(root, from));
  const target = path.join(root, to);
  if (process.argv.includes('--check')) {
    if (!fs.existsSync(target) || !fs.readFileSync(target).equals(content)) throw new Error(`Regenerate ${to} with npm run vendor:pinyin`);
  } else {
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.writeFileSync(target, content);
  }
}

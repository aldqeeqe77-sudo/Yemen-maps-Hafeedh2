'use strict';

const fs = require('fs');
const path = require('path');
const assert = require('assert');

const htmlPath = path.join(__dirname, '..', 'android', 'app', 'src', 'main', 'assets', 'index.html');
const html = fs.readFileSync(htmlPath, 'utf8');

assert.match(html, /<html[^>]*lang="ar"[^>]*dir="rtl"/, 'Android HTML must be Arabic and RTL');
assert.match(html, /id="ymhUndo"/, 'Undo control must exist');
assert.match(html, /id="ymhSave"/, 'Save control must exist');
assert.match(html, /id="ymhSave"[\s\S]*?persistFullAppStateToPhoneDB/, 'Save control must persist application state');
assert.match(html, /ymhSave.*fa-floppy-disk|fa-floppy-disk.*ymhSave/, 'Save control must use a clear save icon');
assert.match(html, /event\.key\.toLowerCase\(\)==='z'/, 'Undo must support the Ctrl/Cmd+Z shortcut');
assert.match(html, /event\.key\.toLowerCase\(\)==='s'/, 'Save must support the Ctrl/Cmd+S shortcut');

console.log('Civilian UI save/undo tests: PASS');

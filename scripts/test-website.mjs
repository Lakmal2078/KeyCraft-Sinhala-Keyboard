// Run with node --test scripts/test-website.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { runInNewContext } from 'node:vm';

const read = name => readFileSync(new URL('../docs/' + name, import.meta.url), 'utf8');

async function stats(pages, latest = {tag_name: 'v1.4.7'}) {
  const fields = {};
  const document = {
    getElementById(id) { return fields[id] = {parentElement: {hidden: true}}; }
  };
  const fetch = async url => {
    const page = new URL(url).searchParams.get('page');
    const data = page ? pages[Number(page) - 1] : latest;
    return {ok: !!data, json: async () => data};
  };
  runInNewContext(read('releases.js'), {document, fetch});
  await new Promise(resolve => setImmediate(resolve));
  return fields;
}

const release = {assets: [
  {name: 'app.APK', state: 'uploaded', download_count: 3},
  {name: 'app.apk.sha256', state: 'uploaded', download_count: 9}
]};

test('count uploaded APKs across pages, excluding drafts and hashes', async () => {
  const result = await stats([Array(100).fill(release), [release, {...release, draft: true}]]);
  assert.equal(result['latest-tag'].textContent, 'v1.4.7');
  assert.equal(result['apk-total'].textContent, '303');
  assert.equal(result['apk-total'].parentElement.hidden, false);
});

test('hide incomplete totals and tolerate independent API failures', async () => {
  const result = await stats([Array(100).fill(release)]);
  assert.equal(result['apk-total'], undefined);
  assert.equal(result['latest-tag'].textContent, 'v1.4.7');
  assert.equal((await stats([[]], null))['apk-total'].textContent, '0');
});

function createDemo() {
  const html = read('index.html');
  const elements = {};
  const element = () => ({
    classList: {toggle() {}}, setAttribute() {}, focus() {},
    replaceChildren() { this.children = []; },
    appendChild(child) { this.children.push(child); },
    addEventListener(name, handler) { this[name] = handler; }
  });
  const document = {
    createElement: element,
    getElementById(id) {
      assert.ok(html.includes('id="' + id + '"'));
      return elements[id] ??= element();
    }
  };
  let copied;
  const navigator = {clipboard: {writeText(text) { copied = text; }}};
  const demo = html.slice(html.indexOf('const wordMap ='), html.indexOf('document.querySelectorAll("[data-example]")'));
  runInNewContext(demo, {document, navigator, state: {lang: 'en'}});
  return {elements, getCopied: () => copied};
}

test('choose the last Latin word after a long paste and clear stale suggestions', () => {
  const {elements} = createDemo();
  const input = elements['singlish-input'];
  const strip = elements['candidate-strip-sim'];
  input.value = 'a'.repeat(10000) + ' AmMa! ඔබ 😊';
  input.input();
  assert.equal(strip.children[0].textContent, 'AmMa');
  strip.children[0].click();
  assert.ok(elements['sinhala-output'].textContent.endsWith(' AmMa! ඔබ 😊'));
  input.value = 'ඔබ 😊 123';
  input.input();
  assert.equal(strip.children.length, 0);
  assert.equal(elements['sinhala-output'].textContent, input.value);
});

test('preserve mixed text and spacing on selection, copy and clear', async () => {
  const {elements, getCopied} = createDemo();
  const input = elements['singlish-input'];
  input.value = 'aayuboovan!\n  amma?  ඔබ';
  input.input();
  assert.equal(elements['sinhala-output'].textContent, 'ආයුබෝවන්!\n  අම්මා?  ඔබ');
  elements['candidate-strip-sim'].children[0].click();
  await elements['copy-result'].click();
  assert.equal(getCopied(), 'ආයුබෝවන්!\n  amma?  ඔබ');
  elements['clear-input'].click();
  assert.equal(elements['sinhala-output'].textContent, '');
  assert.equal(elements['candidate-strip-sim'].children.length, 0);
});

// Turns the privacy policy and the terms of the app into web pages, one per language.
// The app's own string files are the only source: run this again whenever they change.
//   node tools/legal-pages.mjs
import fs from 'node:fs';

const RES = new URL('../app/src/main/res/', import.meta.url);
const OUT = new URL('../docs/legal/', import.meta.url);
const read = (file) => fs.readFileSync(new URL(file, RES), 'utf8');
const plain = (text) => text.replace(/\\n/g, '\n').replace(/\\(['"])/g, '$1');
const email = read('values/donottranslate.xml').match(/name="support_email"[^>]*>([^<]+)</)[1];

fs.mkdirSync(OUT, { recursive: true });
for (const [lang, folder] of [['en', 'values'], ['tr', 'values-tr']]) {
  const xml = read(`${folder}/strings.xml`);
  for (const page of ['privacy', 'terms']) {
    const title = plain(xml.match(new RegExp(`name="${page}_title">([^<]+)<`))[1]);
    const body = xml.match(new RegExp(`name="${page}_text">([\\s\\S]*?)</string-array>`))[1];
    const items = [...body.matchAll(/<item>([\s\S]*?)<\/item>/g)].map((m) => plain(m[1]));
    const paragraphs = (text) =>
      text.split('\n\n').map((p) => `<p>${p.replace('{email}', `<a href="mailto:${email}">${email}</a>`)}</p>`).join('\n');
    let sections = '';
    for (let i = 0; i < items.length; i += 2) sections += `<h2>${items[i]}</h2>\n${paragraphs(items[i + 1])}\n`;
    const file = lang === 'en' ? `${page}.html` : `${page}-${lang}.html`;
    fs.writeFileSync(new URL(file, OUT), `<!doctype html>
<html lang="${lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>WakeCoach: ${title}</title>
<style>
body { margin: 0; background: #fff1de; color: #2a1e3f; font: 17px/1.55 system-ui, sans-serif; }
header { background: #3a2a63; color: #fff1de; padding: 28px 20px; }
header h1, main { max-width: 640px; margin: 0 auto; }
header h1 { font-size: 28px; }
main { padding: 12px 20px 48px; }
h2 { font-size: 20px; margin: 28px 0 4px; }
p { margin: 6px 0; }
a { color: #c23a22; }
</style>
</head>
<body>
<header><h1>WakeCoach: ${title}</h1></header>
<main>
${sections}</main>
</body>
</html>
`);
  }
}

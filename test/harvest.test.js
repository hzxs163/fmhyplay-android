// Tests frame.js's subtitle harvest (issue #37) on a fake page: real subtitles go to the app, seek-bar pictures and chapters don't.
// node test/harvest.test.js assets/frame.js
const src = require('fs').readFileSync(process.argv[2], 'utf8');
const start = src.indexOf('  const subsSeen'), end = src.indexOf('  let h = 0;');
const body = src.slice(start, end);
const sent = [];
global.window = global; global.AnantPlay = { subtitle: (u, l) => sent.push(u + ' | ' + l) };
global.location = { href: 'https://site.example/watch/1' };
const html = `<video><track kind="subtitles" src="/subs/English.vtt" label="English"><track kind="thumbnails" src="/t/thumbs.vtt"></video>
<script>var p={"tracks":[{"file":"https:\\/\\/cdn.example\\/x\\/sprite.vtt","kind":"thumbnails"},{"file":"https:\\/\\/cdn.example\\/x\\/a1b2.vtt","label":"Arabic","kind":"captions"},{"kind":"chapters","file":"/c/chap.vtt"}]};
var q="https://cdn.example/preview/seek-123.vtt"; var r="https://cdn.example/s/fr.srt";</script>`;
global.document = { querySelectorAll: () => [{ kind: 'subtitles', label: 'English', getAttribute: () => '/subs/English.vtt' }, { kind: 'thumbnails', getAttribute: () => '/t/thumbs.vtt' }], documentElement: { innerHTML: html } };
eval(body + '; harvest();');
const want = ['https://site.example/subs/English.vtt | English', 'https://cdn.example/x/a1b2.vtt | Arabic', 'https://cdn.example/s/fr.srt | '];
const ok = JSON.stringify(sent) === JSON.stringify(want);
console.log(ok ? 'harvest test passed' : 'FAIL\n got  ' + JSON.stringify(sent) + '\n want ' + JSON.stringify(want));
process.exit(ok ? 0 : 1);

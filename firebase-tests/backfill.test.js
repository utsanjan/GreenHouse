// Checks functions/backfill.js against the app's search and username rules, then runs it on the emulator.
const path = require('node:path');
const assert = require('node:assert');
const { execFileSync } = require('node:child_process');
const script = path.resolve(__dirname, '../functions/backfill.js');
const { plan, tokens, usernameKey, hashtags } = require(script);

// Same expectations as the app's SearchTokensTest / ValidatorsTest.
assert.deepStrictEqual(tokens('Utsanjan  Maity'), ['utsanjan', 'maity']);
assert.deepStrictEqual(tokens('José García'), ['jose', 'garcia']);
assert.deepStrictEqual(tokens("O'Brien, Jr."), ['o', 'brien', 'jr']);
assert.strictEqual(tokens('x'.repeat(60))[0].length, 40);
assert.deepStrictEqual(tokens('none'), []);
assert.strictEqual(usernameKey('A.b_c'), 'a,b_c');
assert.strictEqual(usernameKey('@Steve'), 'steve');
assert.strictEqual(usernameKey('.dot'), null);
assert.deepStrictEqual(hashtags('Good old days #Throwback #نجلاء_قباني #throwback #1 a#b'), ['throwback', 'نجلاء_قباني']);
console.log('ok  backfill matches the app\'s search words, username keys and hashtags');

const { update, stats } = plan({
  a: { fullname: 'Ann Lee', username: 'ann.lee', dob: '1 May 2000', gender: 'none' },
  b: { fullname: 'Bob', username: 'ann.lee' },
  c: { username: 'nofullname' },
}, { taken: 'z' });
assert.strictEqual(update['Search/ann/a'], true);
assert.strictEqual(update['Usernames/ann,lee'], 'a');
assert.strictEqual(stats.skippedNames, 1);
assert.strictEqual(update['UserDetails/a/dob'], '1 May 2000');
assert.ok(!('UserDetails/a/gender' in update) && update['Users/a/gender'] === null);
assert.ok(!Object.keys(update).some((k) => k.includes('/c')));
console.log('ok  plan: first owner keeps a username, "none" dropped, unfinished accounts skipped');

const tagged = plan({}, {}, {
  p1: { uid: 'a', description: 'sunny #Beach day', counter: 1700000000000 },
  old: { uid: 'a', description: '#beach', counter: 7, date: '16-March-2024', time: '09:27' },
  none: { uid: 'a', description: 'no tags' },
});
assert.strictEqual(tagged.update['Tags/beach/p1'], 1700000000000);
assert.ok(tagged.update['Tags/beach/old'] > 1700000000000);
assert.strictEqual(tagged.stats.tags, 2);
console.log('ok  plan: posts are listed under their hashtags with their time');

(async () => {
  process.env.GCLOUD_PROJECT = 'demo-greenhouse';
  process.env.FIREBASE_CONFIG = JSON.stringify({ projectId: 'demo-greenhouse', databaseURL: 'http://127.0.0.1:9123?ns=demo-greenhouse' });
  const admin = require(path.resolve(__dirname, '../functions/node_modules/firebase-admin/lib/app/index.js'));
  const { getDatabase } = require(path.resolve(__dirname, '../functions/node_modules/firebase-admin/lib/database/index.js'));
  admin.initializeApp(undefined, 'test');
  const db = getDatabase(admin.getApp('test'));
  await db.ref().set({ Users: { steve: { fullname: 'Steve Nojobs', username: 'steve', relationshipstatus: 'Single' } } });
  const env = { ...process.env };
  const preview = execFileSync('node', [script], { env }).toString();
  assert.ok(preview.includes('Preview only'));
  assert.strictEqual((await db.ref('Search').get()).val(), null);
  execFileSync('node', [script, '--apply'], { env });
  const after = (await db.ref().get()).val();
  assert.deepStrictEqual(after.Search, { steve: { steve: true }, nojobs: { steve: true } });
  assert.strictEqual(after.Usernames.steve, 'steve');
  assert.deepStrictEqual(after.UserDetails.steve, { relationshipstatus: 'Single' });
  assert.ok(!('relationshipstatus' in after.Users.steve));
  console.log('ok  preview writes nothing; --apply upgrades the account');
  const fs = require('node:fs'); const os = require('node:os');
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'bf-'));
  fs.writeFileSync(path.join(dir, 'u.json'), JSON.stringify({ x: { fullname: 'Xi Ye', username: 'xi.ye', dob: '2 Feb 2002' } }));
  fs.writeFileSync(path.join(dir, 'n.json'), 'null');
  execFileSync('node', [script, `--users=${dir}/u.json`, `--usernames=${dir}/n.json`, `--write-plan=${dir}/p.json`]);
  const planned = JSON.parse(fs.readFileSync(path.join(dir, 'p.json'), 'utf8'));
  assert.deepStrictEqual(planned, { 'Search/xi/x': true, 'Search/ye/x': true, 'Usernames/xi,ye': 'x', 'UserDetails/x/dob': '2 Feb 2002', 'Users/x/dob': null });
  fs.rmSync(dir, { recursive: true });
  console.log('ok  file mode writes the same plan for the Firebase CLI');
  process.exit(0);
})().catch((e) => { console.error('FAIL', e); process.exit(1); });

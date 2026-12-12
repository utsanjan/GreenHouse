// Runs the push functions against the database emulator, with a fake messaging service.
const path = require('node:path').resolve(__dirname, '../functions');
process.env.GCLOUD_PROJECT = 'demo-greenhouse';
process.env.FIREBASE_CONFIG = JSON.stringify({ projectId: 'demo-greenhouse', databaseURL: 'http://127.0.0.1:9123?ns=demo-greenhouse' });
const messaging = require(path + '/node_modules/firebase-admin/lib/messaging/index.js');
const sent = [];
messaging.getMessaging = () => ({ sendEachForMulticast: async (m) => { sent.push(m); return { responses: m.fids.map(t => t === 'dead' ? { error: { code: 'messaging/installation-id-not-registered' } } : {}) }; } });
const f = require(path + '/index.js');
const { getDatabase } = require(path + '/node_modules/firebase-admin/lib/database/index.js');
const assert = require('node:assert');
const ev = (val, params) => ({ data: { val: () => val }, params });
(async () => {
  const db = getDatabase();
  await db.ref().set({ Users: { alice: { fullname: 'Alice A' }, bob: { fullname: 'none', username: 'bobby' } },
    Tokens: { bob: { live: 1, dead: 1 }, alice: { a1: 1 } } });
  await f.pushMessage.run(ev({ from: 'alice', text: 'hi bob', timestamp: 1 }, { chatId: 'alice_bob', messageId: 'm1' }));
  assert.deepStrictEqual(sent[0].fids.sort(), ['dead', 'live']);
  assert.deepStrictEqual(sent[0].data, { type: 'message', from: 'alice', title: 'Alice A', body: 'hi bob' });
  assert.strictEqual(sent[0].android.priority, 'high');
  assert.deepStrictEqual(Object.keys((await db.ref('Tokens/bob').get()).val()), ['live']);
  console.log('ok  message push to the other person, stale token removed');
  await f.pushMessage.run(ev({ from: 'bob', image: 'https://x', timestamp: 1 }, { chatId: 'alice_bob', messageId: 'm2' }));
  assert.deepStrictEqual(sent[1].data, { type: 'message', from: 'bob', title: 'bobby', body: '\u{1F4F7} Photo' });
  console.log('ok  photo message; "none" name falls back to username');
  await f.pushMessage.run(ev({ from: 'eve', text: 'x' }, { chatId: 'alice_bob', messageId: 'm3' }));
  assert.strictEqual(sent.length, 2);
  console.log('ok  sender outside the chat ignored');
  await f.pushNotification.run(ev({ type: 'comment', fromUid: 'bob', postKey: 'p1', timestamp: 1 }, { uid: 'alice', noteId: 'n1' }));
  assert.deepStrictEqual(sent[2].data, { type: 'comment', from: 'bob', title: 'GreenHouse', body: 'bobby commented on your post', postKey: 'p1' });
  console.log('ok  comment notification');
  await f.pushNotification.run(ev({ type: 'friend_request', fromUid: 'alice' }, { uid: 'bob', noteId: 'n2' }));
  assert.ok(!('postKey' in sent[3].data));
  await f.pushNotification.run(ev({ type: 'hack', fromUid: 'alice' }, { uid: 'bob', noteId: 'n3' }));
  await f.pushNotification.run(ev({ type: 'like', fromUid: 'carol' }, { uid: 'carol', noteId: 'n4' }));
  await f.pushNotification.run(ev({ type: 'like', fromUid: 'alice' }, { uid: 'nobody', noteId: 'n5' }));
  assert.strictEqual(sent.length, 4);
  console.log('ok  friend request; unknown type, self-notification and no-token users skipped');
  process.exit(0);
})().catch(e => { console.error('FAIL', e); process.exit(1); });

// Exercises every write the app makes (must pass) and the abuses the rules should stop (must fail).
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import firebase from 'firebase/compat/app';
import 'firebase/compat/database';
import { readFileSync } from 'node:fs';

const TS = firebase.database.ServerValue.TIMESTAMP;
const env = await initializeTestEnvironment({
  projectId: 'demo-greenhouse',
  database: { host: '127.0.0.1', port: 9123, rules: readFileSync(new URL('../database.rules.json', import.meta.url), 'utf8') },
});

let pass = 0, fail = 0;
async function t(name, fn) {
  try { await fn(); pass++; console.log('  ok  ', name); }
  catch (e) { fail++; console.log('  FAIL', name, '-', (e.message || e).toString().split('\n')[0]); }
}
const db = (uid) => env.authenticatedContext(uid).database();
const anon = () => env.unauthenticatedContext().database();
const ok = (p) => assertSucceeds(p);
const no = (p) => assertFails(p);

async function seed() {
  await env.clearDatabase();
  await env.withSecurityRulesDisabled(async (c) => {
    await c.database().ref().set({
      Users: {
        alice: { username: 'alice', fullname: 'Alice A', dob: '1 May 2000', gender: 'Female', relationshipstatus: 'Single' },
        bob: { username: 'bob', fullname: 'Bob B' },
        eve: { username: 'eve', fullname: 'Eve E' },
      },
      Usernames: { alice: 'alice', bob: 'bob', eve: 'eve' },
      UserDetails: { bob: { dob: '2 June 1999' } },
      Friends: { bob: { carol: { date: 1 } }, carol: { bob: { date: 1 } } },
      Posts: {
        p1: { uid: 'alice', description: 'hi', counter: 1700000000000 },
        legacy: { uid: 'alice', description: 'old', counter: 7, date: '16-March-2024', time: '09:27', postimage: 'https://x/y.jpg', fullname: 'Alice A',
          comments: { c0: { uid: 'bob', comment: 'old c', username: 'bob', date: '16-March-2024', time: '10:00' } } },
        bobpost: { uid: 'bob', description: 'bob post', counter: 1700000000000 },
      },
      Likes: { p1: { bob: true } },
      FriendRequests: { alice: { bob: { request_type: 'sent' } } }, // legacy "sent" copy: alice sent to bob
      Notifications: { alice: { n1: { type: 'like', fromUid: 'bob', postKey: 'p1', timestamp: 1, read: false } } },
      UserChats: { alice: { bob: { lastMessage: 'yo', lastFrom: 'bob', timestamp: 1, read: false } } },
      Blocks: { eve: { mallory: true } },
    });
  });
}

const note = (from, type, postKey) => ({ type, fromUid: from, postKey: postKey ?? null, timestamp: TS, read: false });

await seed();
console.log('Profiles');
await t('read one profile', () => ok(db('bob').ref('Users/alice').get()));
await t('cannot list all profiles', () => no(db('bob').ref('Users').get()));
await t('signed-out cannot read a profile', () => no(anon().ref('Users/alice').get()));
await t('save profile (existing username)', () => ok(db('alice').ref().update({
  'Users/alice/fullname': 'Alice Ann', 'Users/alice/username': 'alice', 'Users/alice/status': 'hello', 'Users/alice/country': 'India',
  'Users/alice/dob': null, 'Users/alice/gender': null, 'Users/alice/relationshipstatus': null,
  'UserDetails/alice/dob': '1 May 2000', 'UserDetails/alice/gender': 'Female', 'UserDetails/alice/relationshipstatus': null,
})));
await t('claim + switch username in one go', async () => {
  await ok(db('alice').ref('Usernames/alice2').set('alice'));
  await ok(db('alice').ref().update({ 'Users/alice/username': 'alice2', 'Usernames/alice': null }));
});
await t('username with a dot (stored as a comma key)', async () => {
  await ok(db('bob').ref('Usernames/bob,b').set('bob'));
  await ok(db('bob').ref('Users/bob/username').set('bob.b'));
});
await t('invalid registry key rejected', () => no(db('eve').ref('Usernames/EVE').set('eve')));
await t('remove a registry entry that never existed', () => ok(db('eve').ref('Usernames/neverthere').remove()));
await t('cannot remove someone else\'s registry entry', () => no(db('eve').ref('Usernames/alice2').remove()));
await t('cannot take someone else\'s username', () => no(db('alice').ref('Users/alice/username').set('bob')));
await t('cannot claim a taken username key', () => no(db('alice').ref('Usernames/bob').set('alice')));
await t('cannot write private fields into the public profile', () => no(db('bob').ref('Users/bob/dob').set('x')));
await t('cannot write unknown profile fields', () => no(db('bob').ref('Users/bob/isAdmin').set(true)));
await t('profile image must be https', () => no(db('bob').ref('Users/bob/profileimage').set('http://x')));
await t('set profile image', () => ok(db('bob').ref('Users/bob/profileimage').set('https://res.cloudinary.com/x.jpg')));
await t('name too long rejected', () => no(db('bob').ref('Users/bob/fullname').set('x'.repeat(51))));
await t('cannot edit another profile', () => no(db('eve').ref('Users/bob/fullname').set('pwned')));
await t('details: owner reads', () => ok(db('bob').ref('UserDetails/bob').get()));
await t('details: friend reads', () => ok(db('carol').ref('UserDetails/bob').get()));
await t('details: stranger cannot read', () => no(db('eve').ref('UserDetails/bob').get()));
await t('search: write own tokens', () => ok(db('bob').ref().update({ 'Search/bob/bob': true, 'Search/b/bob': true })));
await t('search: cannot write tokens for others', () => no(db('eve').ref('Search/bob/bob').set(true)));
await t('search: prefix query', () => ok(db('eve').ref('Search').orderByKey().startAt('bo').endAt('bo').limitToFirst(20).get()));
await t('usernames: prefix query', () => ok(db('eve').ref('Usernames').orderByKey().startAt('bo').endAt('bo').limitToFirst(20).get()));

await seed();
console.log('Posts and comments');
const post = (uid, extra = {}) => ({ uid, description: 'text', postimages: ['https://res.cloudinary.com/a.jpg'], fullname: 'Bob B', profileimage: 'https://x/p.jpg', counter: TS, ...extra });
await t('feed query', () => ok(db('bob').ref('Posts').orderByChild('counter').limitToLast(20).get()));
await t('create post', () => ok(db('bob').ref('Posts/new1').set(post('bob'))));
await t('create text-only post', () => ok(db('bob').ref('Posts/new2').set({ uid: 'bob', description: 'just text', counter: TS })));
await t('cannot post as someone else', () => no(db('eve').ref('Posts/x').set(post('bob'))));
await t('cannot fake the post time', () => no(db('bob').ref('Posts/x').set(post('bob', { counter: 9999999999999 }))));
await t('max 4 images', () => no(db('bob').ref('Posts/x').set(post('bob', { postimages: ['https://a', 'https://b', 'https://c', 'https://d', 'https://e'] }))));
await t('post too long rejected', () => no(db('bob').ref('Posts/x').set(post('bob', { description: 'x'.repeat(2001) }))));
await t('no unknown post fields', () => no(db('bob').ref('Posts/x').set(post('bob', { likes: 999 }))));
await t('edit own post', () => ok(db('alice').ref('Posts/p1').update({ description: 'edited', edited: true })));
await t('edit legacy post', () => ok(db('alice').ref('Posts/legacy').update({ description: 'edited', edited: true })));
await t('cannot hand own post to someone else', () => no(db('alice').ref('Posts/p1/uid').set('bob')));
await t('cannot change the post time later', () => no(db('alice').ref('Posts/p1/counter').set(1)));
await t('cannot edit others\' posts', () => no(db('eve').ref('Posts/p1').update({ description: 'x' })));
await t('comment with notification', () => ok(db('bob').ref().update({
  'Posts/p1/comments/c1': { uid: 'bob', comment: 'nice', username: 'bob', timestamp: TS },
  'Notifications/alice/nc1': note('bob', 'comment', 'p1'),
})));
await t('cannot comment as someone else', () => no(db('eve').ref('Posts/p1/comments/c2').set({ uid: 'bob', comment: 'x', username: 'bob', timestamp: TS })));
await t('empty comment rejected', () => no(db('bob').ref('Posts/p1/comments/c3').set({ uid: 'bob', comment: '', username: 'bob', timestamp: TS })));
await t('edit own comment', () => ok(db('bob').ref('Posts/p1/comments/c1').update({ comment: 'nicer', edited: true })));
await t('edit legacy comment', () => ok(db('bob').ref('Posts/legacy/comments/c0').update({ comment: 'edited', edited: true })));
await t('post owner deletes a comment', () => ok(db('alice').ref('Posts/p1/comments/c1').remove()));
await t('cannot comment on a deleted post', () => no(db('bob').ref('Posts/gone/comments/c1').set({ uid: 'bob', comment: 'x', username: 'bob', timestamp: TS })));

console.log('Hashtags');
await t('post with tags in one update', () => ok(db('alice').ref().update({
  'Posts/tp': { uid: 'alice', description: 'fun #day', counter: TS }, 'Tags/day/tp': TS,
})));
await t('owner adds a tag on edit', () => ok(db('alice').ref().update({ 'Posts/tp/description': 'fun #day #sun', 'Tags/sun/tp': 1700000000000 })));
await t('others cannot tag my post', () => no(db('bob').ref('Tags/spam/tp').set(1)));
await t('others cannot remove my tags', () => no(db('bob').ref('Tags/day/tp').remove()));
await t('tag value must be a number', () => no(db('alice').ref('Tags/day/tp').set('x')));
await t('tag cannot be too long', () => no(db('alice').ref('Tags/' + 'x'.repeat(41) + '/tp').set(1)));
await t('read posts with a tag', () => ok(db('bob').ref('Tags/day').orderByValue().limitToLast(10).get()));
await t('delete post with its tags', () => ok(db('alice').ref().update({ 'Posts/tp': null, 'Likes/tp': null, 'Tags/day/tp': null, 'Tags/sun/tp': null })));
await t('page comments by time', () => ok(db('bob').ref('Posts/legacy/comments').orderByChild('timestamp').limitToLast(30).get()));

console.log('Likes');
await t('read likes of a post', () => ok(db('eve').ref('Likes/p1').get()));
await t('cannot download all likes', () => no(db('eve').ref('Likes').get()));
await t('like with notification', () => ok(db('eve').ref().update({ 'Likes/p1/eve': true, 'Notifications/alice/nl': note('eve', 'like', 'p1') })));
await t('unlike', () => ok(db('eve').ref('Likes/p1/eve').remove()));
await t('cannot like for someone else', () => no(db('eve').ref('Likes/p1/bob2').set(true)));
await t('author cannot fake likes on own post', () => no(db('alice').ref('Likes/p1').update({ fake1: true, fake2: true })));
await t('cannot like a missing post', () => no(db('eve').ref('Likes/nope/eve').set(true)));
await t('delete own post with its likes', () => ok(db('alice').ref().update({ 'Posts/p1': null, 'Likes/p1': null })));
await t('cannot delete others\' likes list', () => no(db('eve').ref('Likes/bobpost').remove()));

await seed();
console.log('Friends');
await t('send request with notification', () => ok(db('eve').ref().update({
  'FriendRequests/alice/eve': { timestamp: TS }, 'Notifications/alice/nf': note('eve', 'friend_request'),
})));
await t('accept request', () => ok(db('alice').ref().update({
  'FriendRequests/alice/eve': null, 'FriendRequests/eve/alice': null,
  'Friends/alice/eve': { date: TS }, 'Friends/eve/alice': { date: TS },
  'Notifications/eve/na': note('alice', 'friend_accept'),
})));
await t('friend can now read details', () => ok(db('eve').ref('UserDetails/alice').get()));
await t('cannot force a friendship without a request', () => no(db('eve').ref().update({ 'Friends/bob/eve': { date: TS }, 'Friends/eve/bob': { date: TS } })));
await t('cannot accept own legacy "sent" copy', () => no(db('alice').ref().update({ 'Friends/alice/bob': { date: TS }, 'Friends/bob/alice': { date: TS } })));
await t('cannot forge a request to yourself', () => no(db('bob').ref('FriendRequests/bob/eve').set({ timestamp: TS })));
await t('cannot request yourself', () => no(db('bob').ref('FriendRequests/bob/bob').set({ timestamp: TS })));
await t('request then cancel', async () => { await ok(db('bob').ref('FriendRequests/eve/bob').set({ timestamp: TS })); await ok(db('bob').ref().update({ 'FriendRequests/bob/eve': null, 'FriendRequests/eve/bob': null })); });
await t('decline', async () => { await ok(db('bob').ref('FriendRequests/eve/bob').set({ timestamp: TS })); await ok(db('eve').ref().update({ 'FriendRequests/eve/bob': null, 'FriendRequests/bob/eve': null })); });
await t('unfriend', () => ok(db('alice').ref().update({ 'Friends/alice/eve': null, 'Friends/eve/alice': null })));
await t('block', () => ok(db('alice').ref().update({ 'FriendRequests/alice/bob': null, 'FriendRequests/bob/alice': null, 'Friends/alice/bob': null, 'Friends/bob/alice': null, 'Blocks/alice/bob': true })));
await t('blocked user cannot request', () => no(db('bob').ref('FriendRequests/alice/bob').set({ timestamp: TS })));
await t('blocked user cannot notify', () => no(db('bob').ref('Notifications/alice/x').set(note('bob', 'like', 'p1'))));
await t('unblock', () => ok(db('alice').ref('Blocks/alice/bob').remove()));

await seed();
console.log('Notifications');
await t('mark all read', () => ok(db('alice').ref('Notifications/alice').update({ 'n1/read': true })));
await t('cannot notify as someone else', () => no(db('eve').ref('Notifications/alice/x').set(note('bob', 'like', 'p1'))));
await t('unknown notification type rejected', () => no(db('eve').ref('Notifications/alice/x').set(note('eve', 'admin'))));
await t('cannot forge a notification to yourself', () => no(db('alice').ref('Notifications/alice/x').set(note('bob', 'like', 'p1'))));
await t('clear notifications', () => ok(db('alice').ref('Notifications/alice').remove()));

console.log('Chat');
const send = (me, other, body, chat) => db(me).ref().update({
  [`Messages/${chat}/m${Math.random().toString(36).slice(2, 8)}`]: { from: me, ...body, timestamp: TS },
  [`UserChats/${me}/${other}`]: { lastMessage: body.text ?? '📷 Photo', lastFrom: me, timestamp: TS, read: true },
  [`UserChats/${other}/${me}`]: { lastMessage: body.text ?? '📷 Photo', lastFrom: me, timestamp: TS, read: false },
});
await t('send text', () => ok(send('alice', 'bob', { text: 'hi' }, 'alice_bob')));
await t('send photo', () => ok(send('alice', 'bob', { image: 'https://res.cloudinary.com/m.jpg' }, 'alice_bob')));
await t('empty message rejected', () => no(send('alice', 'bob', {}, 'alice_bob')));
await t('cannot send into others\' chat', () => no(send('eve', 'bob', { text: 'x' }, 'alice_bob')));
await t('blocked sender cannot message directly', () => no(db('mallory').ref('Messages/eve_mallory/m1').set({ from: 'mallory', text: 'x', timestamp: TS })));
await t('outsider cannot read chat', () => no(db('eve').ref('Messages/alice_bob').get()));
await t('mark seen', () => ok(db('bob').ref('ChatSeen/alice_bob/bob').set(TS)));
await t('read seen marker', () => ok(db('alice').ref('ChatSeen/alice_bob').get()));
await t('cannot set seen for the other person', () => no(db('alice').ref('ChatSeen/alice_bob/bob').set(TS)));
await t('mark read', () => ok(db('alice').ref('UserChats/alice/bob/read').set(true)));
await t('delete conversation', () => ok(db('alice').ref('UserChats/alice/bob').remove()));

console.log('Tokens and reports');
await t('save push token', () => ok(db('bob').ref('Tokens/bob/abc:DEF-123_x').set(TS)));
await t('cannot read tokens', () => no(db('eve').ref('Tokens/bob').get()));
await t('cannot write others\' tokens', () => no(db('eve').ref('Tokens/bob/t').set(TS)));
await t('report', () => ok(db('eve').ref('Reports').push({ from: 'eve', targetUid: 'bob', postKey: 'bobpost', reason: 'spam', timestamp: TS })));
await t('cannot read reports', () => no(db('eve').ref('Reports').get()));

await seed();
console.log('Account deletion');
await env.withSecurityRulesDisabled(async (c) => {
  await c.database().ref().update({
    'Friends/alice/bob': { date: 1 }, 'Friends/bob/alice': { date: 1 }, 'UserChats/bob/alice': { lastMessage: 'x', lastFrom: 'alice', timestamp: 1, read: true },
    'Blocks/bob/alice': true, 'Search/alice/alice': true, 'Search/a/alice': true, 'Tokens/alice/t1': 1, 'UserDetails/alice': { dob: 'x' },
  });
});
await t('delete everything of an account', () => ok(db('alice').ref().update({
  'Usernames/alice': null, 'Posts/p1': null, 'Likes/p1': null, 'Posts/legacy': null, 'Likes/legacy': null,
  'Friends/bob/alice': null, 'UserChats/bob/alice': null,
  'Users/alice': null, 'UserDetails/alice': null, 'Friends/alice': null, 'FriendRequests/alice': null, 'UserChats/alice': null,
  'Notifications/alice': null, 'Blocks/alice': null, 'Tokens/alice': null, 'Search/alice/alice': null, 'Search/a/alice': null,
})));

console.log(`\n${pass} passed, ${fail} failed`);
await env.cleanup();
process.exit(fail ? 1 : 0);

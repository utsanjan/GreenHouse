/**
 * One-time upgrade of existing accounts, run by you with admin access. The app does the
 * same for each account when its owner next opens it; this does everyone at once, so
 * people show up in search straight away. For every user it:
 *   - indexes the words of their name under Search/{word}/{uid},
 *   - registers their username under Usernames/{name} (dots stored as commas) if it's free,
 *   - moves date of birth, gender and relationship status to UserDetails/{uid}.
 * And for every post, it lists its #hashtags under Tags/{tag}/{postKey} for the hashtag pages.
 *
 * Preview (writes nothing):  node backfill.js --database-url=https://<db>.firebaseio.com
 * Apply:                     node backfill.js --database-url=... --apply
 *
 * Credentials: run `gcloud auth application-default login`, or set
 * GOOGLE_APPLICATION_CREDENTIALS to a service-account key file. Never commit that file.
 *
 * Or, with only the Firebase CLI signed in (`firebase login`), plan from exported JSON:
 *   firebase database:get /Users > users.json
 *   firebase database:get /Usernames > usernames.json
 *   firebase database:get /Posts > posts.json           (optional: hashtags)
 *   node backfill.js --users=users.json --usernames=usernames.json --posts=posts.json --write-plan=plan.json
 *   firebase database:update / plan.json        (a multi-path update, applied atomically)
 */
const { initializeApp } = require("firebase-admin/app");
const { getDatabase } = require("firebase-admin/database");

const PRIVATE = ["dob", "gender", "relationshipstatus"];
const MAX_TOKEN = 40;

const clean = (v) => (typeof v === "string" && v.trim() && v.trim().toLowerCase() !== "none" ? v.trim() : null);

/** Same as the app's UserSearch.fold + SearchTokens.of. */
function tokens(name) {
  const folded = (clean(name) || "").normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim();
  const out = new Set();
  for (const w of folded.split(/[^\p{L}\p{N}]+/u)) {
    if (w) out.add(w.length > MAX_TOKEN ? w.slice(0, MAX_TOKEN) : w);
  }
  return [...out];
}

/** Same as the app's Validators.normalizeUsername / isValidUsername / usernameKey. */
function usernameKey(raw) {
  const u = (raw || "").trim().toLowerCase().replace(/^@/, "");
  if (!/^[a-z0-9._]{3,20}$/.test(u) || u.startsWith(".") || u.endsWith(".")) return null;
  return u.replace(/\./g, ",");
}

const MAX_TAG = 40;
const MAX_TAGS_PER_POST = 10;
const MIN_EPOCH_MS = 978307200000;

/** Same as the app's Hashtags.tags: lower-cased, not only digits, at most 10 per post. */
function hashtags(text) {
  const out = new Set();
  for (const m of String(text || "").matchAll(/(?<![\p{L}\p{N}_&])#([\p{L}\p{N}_]+)/gu)) {
    const tag = m[1].toLowerCase();
    if (tag.length <= MAX_TAG && !/^[0-9_]+$/.test(tag) && out.size < MAX_TAGS_PER_POST) out.add(tag);
  }
  return [...out];
}

/** A post's time in ms, like the app's Post.createdAt (old posts stored "16-March-2024" and "09:27"). */
function postTime(post) {
  if (typeof post.counter === "number" && post.counter > MIN_EPOCH_MS) return post.counter;
  const t = Date.parse(`${String(post.date || "").replace(/-/g, " ")} ${post.time || "00:00"}`);
  return Number.isFinite(t) ? t : 0;
}

/** Builds the multi-path update for every account and post. Exported for the tests. */
function plan(users, usernames, posts) {
  const update = {};
  const claimed = { ...usernames };
  const stats = { users: 0, tokens: 0, usernames: 0, moved: 0, skippedNames: 0, tags: 0 };
  for (const [key, post] of Object.entries(posts || {})) {
    if (!post || typeof post !== "object") continue;
    for (const tag of hashtags(post.description)) {
      update[`Tags/${tag}/${key}`] = postTime(post);
      stats.tags++;
    }
  }
  for (const [uid, user] of Object.entries(users || {})) {
    if (!user || typeof user !== "object" || !clean(user.fullname)) continue;
    stats.users++;
    for (const word of tokens(user.fullname)) {
      update[`Search/${word}/${uid}`] = true;
      stats.tokens++;
    }
    const key = usernameKey(user.username);
    if (key && !claimed[key]) {
      update[`Usernames/${key}`] = uid;
      claimed[key] = uid;
      stats.usernames++;
    } else if (key && claimed[key] !== uid) {
      stats.skippedNames++; // someone else already holds it
    }
    for (const field of PRIVATE) {
      if (user[field] === undefined) continue;
      const value = clean(user[field]);
      if (value) update[`UserDetails/${uid}/${field}`] = value.slice(0, 30);
      update[`Users/${uid}/${field}`] = null;
      stats.moved++;
    }
  }
  return { update, stats };
}

function summary(stats) {
  return `${stats.users} accounts: ${stats.tokens} search entries, ${stats.usernames} usernames to register, `
    + `${stats.moved} private fields to move, ${stats.skippedNames} usernames already taken by someone else; `
    + `${stats.tags} hashtag entries.`;
}

/** Offline mode: read exported JSON, write the update as a JSON file for `firebase database:update`. */
function planFromFiles() {
  const fs = require("node:fs");
  const arg = (name) => {
    const a = process.argv.find((x) => x.startsWith(`--${name}=`));
    return a ? a.slice(name.length + 3) : null;
  };
  const read = (f) => (f ? JSON.parse(fs.readFileSync(f, "utf8") || "null") : null);
  const { update, stats } = plan(read(arg("users")), read(arg("usernames")), read(arg("posts")));
  fs.writeFileSync(arg("write-plan"), JSON.stringify(update, null, 1));
  console.log(summary(stats));
  console.log(`Wrote ${Object.keys(update).length} paths to ${arg("write-plan")}.`);
}

async function main() {
  if (process.argv.some((a) => a.startsWith("--write-plan="))) {
    planFromFiles();
    return;
  }
  const urlArg = process.argv.find((a) => a.startsWith("--database-url="));
  const apply = process.argv.includes("--apply");
  if (!urlArg && !process.env.FIREBASE_DATABASE_EMULATOR_HOST) {
    console.error("Pass --database-url=https://<your-db>.firebaseio.com");
    process.exit(2);
  }
  initializeApp(urlArg ? { databaseURL: urlArg.split("=")[1] } : undefined);
  const db = getDatabase();
  const [users, usernames, posts] = await Promise.all(
    [db.ref("Users").get(), db.ref("Usernames").get(), db.ref("Posts").get()]);
  const { update, stats } = plan(users.val(), usernames.val(), posts.val());
  console.log(summary(stats));
  if (!apply) {
    console.log("Preview only. Run again with --apply to write these changes.");
    return;
  }
  const paths = Object.keys(update);
  for (let i = 0; i < paths.length; i += 500) {
    const chunk = {};
    for (const p of paths.slice(i, i + 500)) chunk[p] = update[p];
    await db.ref().update(chunk);
  }
  console.log(`Done: wrote ${paths.length} paths.`);
}

module.exports = { plan, tokens, usernameKey, hashtags };
if (require.main === module) {
  main().then(() => process.exit(0), (e) => { console.error(e); process.exit(1); });
}

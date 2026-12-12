/**
 * GreenHouse push notifications.
 *
 * The app writes a message to Messages/{chatId}/{key} or an in-app notification to
 * Notifications/{uid}/{key}; these functions look up the recipient's device tokens
 * (Tokens/{uid}/{token}) and send them a data message. The app builds the notification
 * itself (see app/.../push/Push.java), so it can open the right screen and stay quiet
 * when that chat is already on screen. Devices are stored by Firebase Installation ID
 * (the app's FirebaseMessaging.register() / onRegistered flow).
 */
const { onValueCreated } = require("firebase-functions/v2/database");
const logger = require("firebase-functions/logger");
const { initializeApp } = require("firebase-admin/app");
const { getDatabase } = require("firebase-admin/database");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

// Realtime Database triggers must run in the database's region (set it in functions/.env).
const region = process.env.DATABASE_REGION || "us-central1";

const PHOTO = "\u{1F4F7} Photo";
const ACTIVITY_TEXT = {
  like: "liked your post",
  comment: "commented on your post",
  friend_request: "sent you a friend request",
  friend_accept: "accepted your friend request",
};

async function displayName(uid) {
  const snap = await getDatabase().ref(`Users/${uid}`).get();
  const user = snap.val() || {};
  const clean = (v) => (typeof v === "string" && v.trim() && v.trim().toLowerCase() !== "none" ? v.trim() : null);
  return clean(user.fullname) || clean(user.username) || "Someone";
}

const STALE = new Set([
  "messaging/installation-id-not-registered",
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

/** Sends a data message to every device of `uid`, dropping IDs that no longer work. */
async function sendTo(uid, data, urgent) {
  const tokensRef = getDatabase().ref(`Tokens/${uid}`);
  const tokens = Object.keys((await tokensRef.get()).val() || {});
  if (tokens.length === 0) return;
  const result = await getMessaging().sendEachForMulticast({
    fids: tokens,
    data,
    android: { priority: urgent ? "high" : "normal", ttl: 24 * 60 * 60 * 1000 },
  });
  const stale = {};
  result.responses.forEach((r, i) => {
    if (r.error && STALE.has(r.error.code)) {
      stale[tokens[i]] = null;
    }
  });
  if (Object.keys(stale).length) {
    await tokensRef.update(stale);
    logger.info(`Removed ${Object.keys(stale).length} stale token(s) for ${uid}`);
  }
}

exports.pushMessage = onValueCreated({ ref: "/Messages/{chatId}/{messageId}", region }, async (event) => {
  const message = event.data.val() || {};
  const [a, b] = event.params.chatId.split("_");
  const from = message.from;
  if (!from || (from !== a && from !== b)) return;
  const to = from === a ? b : a;
  const body = typeof message.text === "string" ? message.text.slice(0, 300) : PHOTO;
  await sendTo(to, { type: "message", from, title: await displayName(from), body }, true);
});

exports.pushNotification = onValueCreated({ ref: "/Notifications/{uid}/{noteId}", region }, async (event) => {
  const note = event.data.val() || {};
  const text = ACTIVITY_TEXT[note.type];
  if (!text || !note.fromUid || note.fromUid === event.params.uid) return;
  const name = await displayName(note.fromUid);
  const data = { type: note.type, from: note.fromUid, title: "GreenHouse", body: `${name} ${text}` };
  if (typeof note.postKey === "string") data.postKey = note.postKey;
  await sendTo(event.params.uid, data, false);
});

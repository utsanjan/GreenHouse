# Backend setup

Steps for the parts of GreenHouse that live outside the app: database rules, push notifications and image uploads.

## 1. Database rules

`database.rules.json` controls who can read and write each part of the database. It also checks the shape and size of everything written: post length, at most 4 images, server timestamps, valid usernames and so on.

Test before deploying (needs the Firebase CLI; version 16 and newer need Java 25 or newer):

```sh
npm --prefix firebase-tests install
firebase emulators:exec --only database --project demo-greenhouse "npm --prefix firebase-tests test"
```

Deploy:

```sh
firebase use <your-project-id>
firebase deploy --only database
```

Deploy the rules once everyone is on the new app version. Older versions download the whole user list and every like, and these rules no longer allow that. People still on an old version would see empty lists.

### Upgrade existing accounts

Search now uses a server-side index, and the private profile fields (birthday, gender, relationship) have moved to `UserDetails`. Each account is upgraded when its owner next opens the new app. Until then, that person doesn't appear in search.

Hashtags have an index too, under `Tags`. New and edited posts are added to it by the app, but older posts only appear on a hashtag's page after the backfill.

To upgrade every account and index every post at once:

```sh
npm --prefix functions install
gcloud auth application-default login            # or set GOOGLE_APPLICATION_CREDENTIALS
node functions/backfill.js --database-url=https://<your-db>.firebaseio.com           # preview
node functions/backfill.js --database-url=https://<your-db>.firebaseio.com --apply   # write
```

The preview prints what would change and writes nothing. Run it again after deploying new rules: it only fills in what's missing.

## 2. Push notifications (Cloud Functions)

`functions/index.js` sends a push when someone gets a message, a like, a comment or a friend request. Cloud Functions need the Blaze (pay-as-you-go) plan. A small app stays well inside the free allowance.

1. Copy `functions/.env.example` to `functions/.env`.
2. Set `DATABASE_REGION` to your database's region. It's shown in the database URL in the Firebase console.
3. Deploy:

   ```sh
   npm --prefix functions install
   firebase deploy --only functions
   ```

The app registers each device with Firebase Cloud Messaging. It stores the device's installation ID under `Tokens/{uid}`. When a send fails because a device signed out or uninstalled, the function deletes that ID.

## 3. Image uploads (Cloudinary)

The app uploads with an unsigned upload preset. Anyone who extracts the preset name from the APK can use it, so limit what it accepts. In the Cloudinary console, go to **Settings → Upload → Upload presets** and edit the preset the app uses:

- **Allowed formats:** `jpg, png, webp, heic`
- **Max file size:** 10 MB. The app already shrinks photos to at most 2048 px before uploading.
- **Folder:** keep uploads inside `greenhouse/`. The app uses `greenhouse/posts`, `greenhouse/profiles` and `greenhouse/chats`.
- **Incoming transformation:** `c_limit,w_2048,h_2048`. This caps the size of anything uploaded around the app.
- **Use filename / unique filename:** off / on. Uploads can't then overwrite each other.

For full protection, sign uploads on a server, for example in a Cloud Function next to the push functions. The app would then ask the function for a signature before each upload.

Chat photos are public on Cloudinary to anyone who has the link, like post photos. The links are long and random, but anyone a link is shared with can open it.

## 4. Continuous integration

`.github/workflows/ci.yml` runs on every push to master and every pull request. It runs the unit tests, lint and a debug build of the app, and the rules and functions tests above.

The build needs `app/google-services.json`, which is not in the repository. Without it, CI builds with a placeholder config: everything compiles and the tests run, but that build can't reach Firebase. To build with the real config, add a repository secret named `GOOGLE_SERVICES_JSON` (**Settings → Secrets and variables → Actions**) whose value is the whole content of your `google-services.json`.

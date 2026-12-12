# GreenHouse privacy policy (draft)

_Last updated: [date]. Fill in the bracketed parts before publishing._

GreenHouse is a small social app for sharing posts and photos with friends. This page explains what the app stores and why.

## What we collect

- **Account:** your email address and password. Sign-in is handled by Google Firebase Authentication; we never see your password.
- **Profile:** your name, username, profile picture and anything else you add: bio, country, date of birth, gender, relationship status. All of these except name and username are optional. Other signed-in users can see your name, username, picture, bio and country. Only you and your friends can see your date of birth, gender and relationship status.
- **Search:** the words of your name are stored in a search index so other users can find you.
- **Content:** your posts, the photos in them, your comments and your likes. Other signed-in users can see them.
- **Social:** your friends, friend requests, the people you block, and the reports you file.
- **Messages:** direct messages and photos between you and another user, and when each of you last opened the conversation (to show "Seen"). Only the two of you can read the messages. Photos are stored on Cloudinary, where anyone who has a photo's link can open it.
- **Notifications:** an ID for each device you're signed in on, so we can send you push notifications. It's removed when you delete your account, and stops working when you sign out.
- **Drafts:** if you leave a new post unfinished and choose to save it, its text is kept on your device until you post or discard it. It is never uploaded.
- **Crash reports:** if the app crashes, Firebase Crashlytics sends technical details: device model, Android version and what the app was doing. These reports do not include your posts or messages.

## Where it's stored

- Text data is stored in **Google Firebase Realtime Database**.
- Photos are stored on **Cloudinary**.
- Both services keep data on their own servers, which may be outside your country.

## Permissions

- **Notifications:** to show push notifications. You can turn them off in **Settings → Notifications**.
- **Photos:** you pick photos to upload with Android's photo picker, so the app only sees the ones you choose.
- **Storage (Android 9 and older only):** needed to save a photo to your gallery when you choose **Save to Photos**. Newer Android versions don't need it.

When you share a post or a photo, Android's share sheet sends it to the app you choose. That app's own privacy policy applies from there.

## How it's used

We use your data only to run the app: show your posts and profile, deliver messages and notifications, and look into reports. We don't sell it or use it for advertising.

## Deleting your data

You can delete your account in **Settings → Delete account**. This removes:
- your profile
- your posts with their likes and comments
- your friendships, friend requests and notifications
- your conversation list
- your private profile details, search entries and device IDs

Some things stay after deletion:
- Messages you sent remain in the other person's conversation.
- Uploaded photos stay on Cloudinary until we remove them. Contact us at [email] to have them removed sooner.

## Children

GreenHouse is not intended for children under 13.

## Contact

[Your name / email]

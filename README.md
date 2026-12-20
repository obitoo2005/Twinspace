# Twinspace

[![Android](https://github.com/obitoo2005/Twinspace/actions/workflows/android.yml/badge.svg)](https://github.com/obitoo2005/Twinspace/actions/workflows/android.yml)

Create multiple independent installations of compatible Android launcher apps. Android 12 or later is required. The app targets Android 17. No root or work profile is required.

## Original apps in a work profile (recommended for ChatGPT)

1. Install or update Twinspace using the [signed release APK](https://github.com/obitoo2005/Twinspace/releases/latest). Keep your existing installation and its keys when updating.
2. Tap **Work profile → Set up** and review Android’s consent screens. Android makes Twinspace the profile owner of a new work profile. This gives it administrative authority within that profile. Setup is optional. Existing managed profiles are left in place.
3. Return to **Work profile** or open the briefcase-marked Twinspace in the launcher’s Work tab. Tap **Work apps → Install ChatGPT from Google Play**. Sign in to work Google Play and install the app published by OpenAI. Install or update Chrome there if the login browser is unavailable.
4. Launch the briefcase-marked ChatGPT and sign in separately. For other apps, use **Open work Google Play**. Each package can have one installation in the work profile with separate data and the publisher’s signing identity. A re-signed copy cannot be converted into an official installation.

Work profiles require device support and an available profile slot. A paused profile can be resumed through Android’s Work tab. Removing a work profile through Android Settings erases its apps, accounts and local data. Back up anything important first. Twinspace does not migrate credentials or personal app data.

For direct copying after setup, open **personal Twinspace → Apps → select an app → Copy to Work**. Confirm in the work profile. Twinspace sends the package name and installed APK paths to the work profile. It streams the original base and split APKs to Android’s installer without modifying them. System apps and devices that restrict APK access may require installation through work Google Play instead.

Google Play, account eligibility, device integrity and service policies can still affect sign-in. The Android 12 emulator test provisions a real profile and checks that both users run the same sample APK under distinct UIDs. Its Google APIs image lacks Play Store. It does not authenticate with ChatGPT.

## Numbered APK copies

1. Download **Twinspace.apk** from [Releases](https://github.com/obitoo2005/Twinspace/releases/latest) and install it. The release includes a SHA-256 checksum.
2. Select an installed app you have permission to copy. If Android prompts you, allow installations from Twinspace, return to the list and select the app again.
3. Choose an unused number from 1 to 999. Add a display name or keep the default. Keep Twinspace visible during preparation and confirm the Android installation.
4. Launch from **My copies** or your device launcher. Each copy starts with fresh app data. Sign in separately.

Use the same source and number to update a copy after updating the original. Android can reject downgrades. Remove individual copies through Android app settings. You can revoke installation access between uses.

## Compatibility

**ChatGPT sign-in** can fail before authentication in a re-signed copy. Choose **Accounts** beside ChatGPT or an existing copy in Twinspace. **Work profile** starts the separate installation flow above. **More → Original app** opens the original installation, where Settings → Switch account → Add account lets you add a second account when available. **Browser** opens chatgpt.com in a browser you choose. These sessions stay outside the copy. Twinspace never handles credentials or transfers sessions. See [OpenAI’s account switching instructions](https://help.openai.com/en/articles/20001068-using-multiple-chatgpt-accounts-on-web-and-mobile).

Twinspace edits binary manifest attributes in the installed base and split APKs, preserves existing code and resources, and signs each set with a separate Android Keystore key. For example, copy 2 of `org.example.notes` becomes `org.example.notes.twin2`. Copies have separate Android app IDs and storage. They do not inherit accounts, files, permissions or automatic store updates.

- Apps that depend on a fixed package name, signing certificate, licensed content, integrity checks, custom providers, native code or external services may fail to install, launch or sign in. Twinspace leaves these checks intact.
- Some apps override their label or use an activity label that differs from the app name. Icons are preserved.
- Only visible launcher apps are listed. Shared user IDs are unsupported. Device policy and Android installation restrictions still apply.
- Allow free space for a temporary APK, signed copies and Android’s installation session. Very large apps may take several minutes.

## Privacy and updates

Twinspace requests permission to initiate installation. It has no Internet or broad storage permission. Copies retain the source app’s own requested permissions. Review them before use.

Keep Twinspace installed and preserve its data. Losing its device-local signing keys prevents in-place updates of existing copies. Removing an installed copy erases its private data. Back up important data inside the copied app first.

## GitHub Actions

[The workflow](.github/workflows/android.yml) builds the app and a sample Android app, then runs instrumentation and installation tests on hosted emulators. It checks key reuse for updates, distinct signatures across copies, separate Android user IDs and launches alongside the original. A successful main-branch run signs the release APK using repository secrets `SIGNING_KEY` (base64 PKCS#12) and `SIGNING_PASSWORD`, verifies it with apksigner, and publishes the APK and checksum. This release signing identity is separate from every device’s clone keys.

# Thunder Lock Styles

`com.thunder.lockstyles`: the lock screen clock editor of Thunder OS. Faces, elements, widgets, weather, media,
colours, fonts, AOD looks and depth effect.

## How it fits together
- **Thunder Styles** keeps the saved screens. **Customise** / **+** opens this app (`com.thunder.lockstyles.action.EDIT`);
  Back returns, and Styles reads the screen through `ScreenBridgeProvider` (`content://com.thunder.lockstyles.screens`,
  only `com.thunder.styles` may call it).
- **Thunder Lock Engine** (dex in `framework.jar`) draws the lock screen in SystemUI and reads its settings from
  `content://com.thunder.lockstyles.prefs`.

No LSPosed or Xposed module is needed. There is no app drawer icon. Update all three together.

## ROM install
- Install the APK as a system app.
- Copy `rom/default-permissions-thunderlockstyles.xml` to `/system_ext/etc/default-permissions/`.

## Build
GitHub Actions: **Build Dev APK** (on push to `main`, or **Run workflow**) and **Build Release APK** (manual).
Without a `KEYSTORE` secret the APK is debug signed.

## Credits and license
Based on [XMorphClock](https://github.com/Mahmud0808/XMorphClock) by [DrDisagree](https://github.com/Mahmud0808),
renamed and modified for Thunder OS (December 2026).

Copyright (C) 2026 Mahmudul Hasan Khan. Licensed under the [GNU GPL v3 or later](LICENSE), without any warranty.

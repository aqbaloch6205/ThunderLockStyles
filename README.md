# Thunder Lock Styles

Animated, morphing lockscreen clock styles for **Thunder A17**. This is the settings/editor app that goes with
[Thunder Lock Engine](../ThunderLockEngine): it holds the 86 clock faces, the editor, weather/lyrics/steps/calendar
data sources and the UI. The engine (in the ROM's framework dex) reads everything from this app.

## Credit

**Thunder Lock Styles is a port of [XMorphClock](https://github.com/Mahmud0808/XMorphClock) by DrDisagree (Mahmud0808).**
The clock engine, the faces, the editor, the glass UI and the data pipeline are his work. Thunder only changes how the
app is wired into the ROM. Licensed **GPL-3.0** like the original: keep `LICENSE` and `NOTICE.md`, keep this repo public.

## What changed vs XMorphClock
- Package / applicationId: `com.drdisagree.xmorphclock` -> `com.thunder.lockstyles`. App name: Thunder Lock Styles.
- Authorities and actions match the engine: prefs `com.thunder.lockstyles.prefs`, frame `com.thunder.lock.frame`,
  broadcasts `com.thunder.lock.action.*`.
- No Xposed. The `xposed/` module layer is gone (it lives on as `com.thunder.lock.host.*` in the engine, hooked from smali);
  `XposedServiceSource` became `RemoteLinkSource`, which writes the mirror prefs/files that `RemotePrefsProvider` serves.
  The Status screen treats the Thunder ROM as the "framework" and trusts SystemUI's hook report.
- Fonts are no longer app resources. They load like the engine does: from `/system/product/fonts/ThunderClock`
  (`engine/ThunderFonts.kt`, matched by name, ignoring case/punctuation/suffix). A missing file falls back to the system font.
- App UI font (Roboto Flex) uses the same folder (`ui/theme/FlexFont.kt`).
- Dropped: LSPosed/Vector logs, root log paths of the Xposed module, `lock_smartspace` layout, upstream CI/issue templates.
- Shared keys that must stay in sync with the engine and were kept as-is: `xmorph` (prefs group), `xmorph_remote` (mirror).

## Fonts to put in `/system/product/fonts/ThunderClock`
`morph_roboto_flex` (UI + default clock font) plus, optional, any of:
font_abril, font_anton, font_archivo, font_bagel_fat, font_bebas, font_big_shoulders, font_bodoni, font_caveat, font_caveat_brush, font_dm_serif, font_doodle, font_doto, font_dynapuff, font_figtree, font_fraunces, font_fredoka, font_gloock, font_gochi, font_google_sans_flex, font_instrument_serif, font_inter, font_jetbrains_mono, font_lexend, font_londrina, font_major_mono, font_manrope, font_mansalva, font_michroma, font_monoton, font_montserrat, font_nunito, font_orbitron, font_oswald, font_outfit, font_playfair, font_plus_jakarta, font_quicksand, font_rubik, font_sedgwick, font_share_tech_mono, font_shrikhand, font_sora, font_space_grotesk, font_symbols, font_unbounded, font_urbanist

(`.ttf` / `.otf`, variable fonts keep their axes.) Font licences are in `app/src/main/assets/licenses`.

## Build
Actions -> "Build Thunder Lock Styles APK". Not compiled in the porting environment (no network), so the first CI run
may show a few compile errors to fix.

## Depth effect model (IS-Net + Depth Anything V2)

Two models, one download: IS-Net finds a clear subject; when there is none (landscapes), Depth Anything V2 Small tells
near from far and the nearest layer becomes the subject. The depth file has no MD5 yet (`DepthModel.DEPTH`), only a size check.


The depth effect finds the wallpaper subject with IS-Net (`isnet-general-use`, Apache-2.0) on ONNX Runtime, inside this
app, with no Google Play services / ML Kit. The ~170 MB model is not in the APK and is not downloaded by itself: the
**Depth** tab (left segment, next to Clock / Widgets / Wallpapers) has the download. The depth switch stays off and locked
until the model is on the device.

The download runs in the background with a "Thunder Intelligence is landing on your device" notification (progress, Pause /
Resume), and the same Pause / Resume / progress is in the Depth tab and in Settings > Depth effect. It always continues
from the byte it stopped at (pause, lost connection, reboot, killed app); a partial file whose size or range the server
does not confirm, or a finished file whose MD5 is wrong, is deleted and the download starts again from 0.

To ship it with a ROM instead, put it at `/system_ext/etc/thunder/depth/isnet.onnx` (or `/product/etc/...`); the app
uses that, treats the model as downloaded and never downloads.

Cutout controls (Depth tab, and Settings > Depth effect): sensitivity, edge, softness. The model
output is cached per wallpaper, so changing them re-shapes the cutout without running the model again.

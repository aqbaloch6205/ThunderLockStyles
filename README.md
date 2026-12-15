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

## Depth effect model (IS-Net)

The depth effect finds the wallpaper subject with IS-Net (`isnet-general-use`, Apache-2.0) on ONNX Runtime, inside this
app. It no longer uses Google Play services / ML Kit, so ROM SELinux policy for GMS module files does not matter.

Model file, first match wins:

1. `/system_ext/etc/thunder/depth/isnet.onnx` (or `/product/etc/thunder/depth/isnet.onnx`): ship it with the ROM, no APK bloat.
2. `app/src/main/assets/depth/isnet.onnx`: CI downloads it (MD5 checked); for a local build download it from
   https://github.com/danielgatis/rembg/releases/download/v0.0.0/isnet-general-use.onnx

Cutout controls (editor, with nothing selected, and Settings > Depth effect): sensitivity, edge, softness. The model
output is cached per wallpaper, so changing them re-shapes the cutout without running the model again.

# AImoji — Personal Android Keyboard (no Play Store needed)

## YES, you can use this on just your phone — here's how (free)

### Option A: Easiest — cloud build (no PC setup, 10 min)
1. Create free GitHub account, upload this `aimoji-android` folder to a new repo
2. Go to Actions → Build APK → Run → download `aimoji-apk` artifact
3. Send the `.apk` to your phone (Drive / WhatsApp / USB)
4. On phone: tap APK → Allow "Install unknown apps" → Install
5. Open AImoji → Enable → Switch to AImoji. Done — works in WhatsApp, Chrome, everywhere.

### Option B: Android Studio (full control)
1. Install Android Studio → Open `aimoji-android`
2. Run on your phone via USB (developer mode) or Build → Build APK
3. Install the APK the same way.

## Fully customizable (your request)
- Edit ONE file: `app/src/main/java/com/aimoji/keyboard/ThemeConfig.kt`
- Change: name, colors, key height, vibration, number row, 6 themes, emoji packs
- Add your own emojis to any pack list, rebuild (2 min via GitHub Actions).

## Integrity / safety
- 100% offline: no internet permission, no accounts, no tracking
- No "Full Access" harvesting — keystrokes never leave your phone
- Package ID `com.aimoji.keyboard`, versioned, signed debug key for personal use
- If Android warns "unknown app" that's normal for sideloading — it's YOUR code
- To remove: long-press app → Uninstall + disable keyboard in Settings

## Costs: $0. No Play Console ($25) needed unless you later share publicly.

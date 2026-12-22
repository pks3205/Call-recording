# Hidden Call Recorder — Android App

Mobile ke liye **hidden call recording app**. Call ke dauran koi beep, popup ya pata nahi chalta, recording aapke choose kiye folder me save hoti hai, aur aap **specific number** ki recording on/off kar sakte ho.

> ⚠️ **Legal note:** Sirf apni calls record karo aur dusri party ki consent lo. Bina consent ke recording kai jagah illegal ho sakti hai. Ye app aapke apne phone ke liye hai.

---

## Features (jo aapne manga tha)

| Aapki requirement | App me kya hai |
|---|---|
| **Hidden rahe** | Icon hide karo, Calculator / Notes ke roop me dikhega. PIN lock bhi hai. |
| **Jis folder me kahu waha save** | "Folder choose karo" button — apna folder (jaise `Music/Calls`) select karo, recording wahi `.m4a` file me save hogi. |
| **Call ke dauran pata na chale** | Auto-record background me, koi beep / vibration / popup nahi. Notification bhi silent "System" wala hai. |
| **Specific number ki recording** | Numbers tab me number add karo, phir mode choose karo: **All calls / Only selected / Exclude selected**. |

Extra: Play / Share / Delete recordings, quality setting, reboot ke baad auto-start, secret dialer code `*#*#7376#*#*` se app kholo (icon hidden ho to).

---

## APK kaise milega (bina Android Studio ke)

> Pehle ek baar GitHub web par workflow add karo: repo → **Add file → Create new file** → path `.github/workflows/build.yml` → `docs/build-workflow.yml` ka content paste karke commit karo. (Arena se workflow file directly push nahi ho sakti, isliye ye step ek baar manual hai.)

1. Is repo ke **Actions** tab me jao → **Build APK** workflow → latest run → **HiddenRecorder-debug-apk** download karo.
2. APK phone me install karo (unknown sources allow karo).
3. App kholo → **Permissions do** (Mic + Phone) → **Start** dabao.
4. **Folder choose karo** → apna folder select karo.
5. **Numbers** tab me jis number ki recording chahiye wo add karo → Home me mode **Only selected** rakho.
6. **Settings** me Hidden mode ON karo → icon Calculator ban jayega.

### Android Studio se build karna ho to
- Android Studio me repo open karo → Gradle sync → Run (Shift+F10). Pehli baar Gradle wrapper generate karne ke liye Android Studio hi use karo (repo me `gradle-wrapper.jar` binary nahi hai, Studio khud bana dega).

---

## Kaam kaise karta hai?

- **Call monitor:** `TelephonyCallback` (Android 12+) / `PhoneStateListener` se call state sunta hai — ringing → offhook → idle. Koi UI nahi khulta.
- **Number filter:** Ringing number ko aapki list se match karta hai (last 10 digit compare, taaki `+91` / `0` se farak na pade). Mode ke hisaab se record ya skip.
- **Recording:** Pehle `VOICE_CALL` try karta hai, fail ho to **Mic + Speakerphone** mode — dono side ki awaaz mic se capture hoti hai. Koi beep nahi.
- **Save:** Recording pehle temp file me banti hai, phir aapke chosen folder (SAF) me copy hoti hai. Naam: `20261222_153045_9876543210_incoming.m4a`

### ⚠️ Android ki limitation (samajh lo)
Android 10+ me Google ne third-party apps ko direct call recording (`VOICE_CALL`) band kar diya hai — wo sirf system / default-dialer apps ke liye hai. Isliye:
- **Rooted phone / purana Android (9 se pehle):** True two-way recording chalegi.
- **Normal phone:** App speaker ON karke mic se record karega — dono side sunai degi, lekin speaker ki awaaz thodi kam clear ho sakti hai. Call ke dauran speaker ON rahega, isliye phone ear se hata ke rakho.

### Hidden ki limitation
Android 14+ me background service ko ek chhota notification dikhana **compulsory** hai — use poori tarah hide nahi kiya ja sakta. App use silent, "System / Running in background" wala rakhta hai (koi recording indicator nahi). Icon hide + disguise + PIN se app hidden rehta hai.

---

## Secret code
Dialer me dial karo: **`*#*#7376#*#*`** → app khul jayega (icon hidden ho to bhi). Kuch phones me ye OEM se block ho sakta hai — tab Calculator/Notes icon use karo.

## Project structure
```
app/src/main/java/com/hiddenrecorder/app/
  MainActivity.kt          — UI (Home / Numbers / Recordings / Settings) + PIN
  data/                    — AppSettings, NumberStore (selected numbers)
  recorder/                — AudioRecorder, CallMonitor, RecorderService, BootReceiver
  util/                    — FileHelper (folder save), StealthHelper (hide/disguise), DialerCodeReceiver
  ui/Theme.kt
```

## Permissions
`RECORD_AUDIO`, `READ_PHONE_STATE`, `READ_CONTACTS`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE_MICROPHONE`, `RECEIVE_BOOT_COMPLETED`, `MODIFY_AUDIO_SETTINGS`

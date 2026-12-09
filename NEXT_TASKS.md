# SmartNotes — Keyingi bosqichlar rejasi (Ovoz + AI + Obuna)

Bu fayl yangi chatda loyihani davom ettirish uchun tayyor texnik topshiriq (handoff) hisoblanadi.

---

## Loyihaning hozirgi holati (v1.2.0, Room v13)

- **Android ilova (`notes/`, `com.raximjonov.smartnotes`):**
  - Rich-text muharrir (`StyleRange.fontSizeSp` 10–48sp, qadam 2sp, Bold/Italic/Underline/Strike, ranglar, checklist, `AutoListHelper`).
  - Eslatmalar va Budulnik (`NoteAlarmScheduler`, `NoteReminderReceiver`, `NoteSystemEventsReceiver`, `ReminderPickerSheet` — 24 soatlik 3D wheel + kalendar, yon menyuda `Eslatmalar` bo'limi).
  - Global qidiruv (ovozli qidiruv, 6 ta filtr chipi, ajratilgan natijalar) va Qayd ichida qidirish (`2 / 5`, Oldingi/Keyingi, avtomatik skroll).
- **Backend (`notes-backend/`):** Cloudflare Workers + D1 + R2 + Upstash Redis (`notes.raximjonov.uz`).
- **Web (`notes-web/`):** SPA web ilova.

---

## 1-bosqich: Ovoz yordamida matn generatsiya qilish (Voice-to-Text)

### Maqsad
Foydalanuvchi ovoz bilan tez yangi qayd yaratishi yoki mavjud qayd ichiga diktovka qilib matn qo'shishi kerak.

### Qilinadigan ishlar (Android)
1. `AndroidManifest.xml`: `RECORD_AUDIO` ruxsatini qo'shish.
2. `ui/voice/VoiceInputSheet.kt` (yoki `VoiceRecorderManager.kt`):
   - Android `SpeechRecognizer` yordamida real-time ovozni matnga aylantirish (O'zbek `uz-UZ`, Rus `ru-RU`, Ingliz `en-US` tillarini tanlash imkoniyati).
   - Jonli ovoz to'lqini (waveform) animatsiyasi, to'xtatish / qayta boshlash / qaydga qo'shish tugmalari.
3. **Asosiy ekranda (`NotesListScreen.kt`):**
   - `+` menyusidagi **"Ovozli eslatma"** tugmasini haqiqiy ovozli qayd yaratish oqimiga ulash (gapirib bo'lgach, matn bilan yangi `NoteEditScreen` ochiladi yoki AI bilan tartiblanadi).
4. **Muharrir ichida (`NoteEditScreen.kt`):**
   - Pastki panel (`EditorToolbar`) ga mikrofon tugmasi qo'shib, kursor turgan joyga ovoz orqali matn kiritish.

---

## 2-bosqich: "SmartNotes" — AI imkoniyatlari

### Arxitektura (Xavfsiz Backend proksi)
- AI API kalitlari **hech qachon** Android ilovada saqlanmaydi.
- Barcha AI so'rovlari `notes-backend` (Cloudflare Workers) orqali `/ai/*` endpointlariga yuboriladi (Bearer JWT auth bilan).
- Provayder: **Gemini API** (masalan, `gemini-2.5-flash` — tez, arzon, o'zbek tilini yaxshi tushunadi). Secret: `wrangler secret put GEMINI_API_KEY`.

### Backend (`notes-backend/`)
1. Yangi D1 migratsiya (`migrations/0008_ai_and_subscriptions.sql`):
   - `users` jadvaliga `plan TEXT NOT NULL DEFAULT 'free'` va `plan_expires_at INTEGER` ustunlari.
   - `ai_usage` jadvali (`user_id`, `date_utc`, `request_count`) — kunlik limit nazorati uchun.
2. `src/routes/ai.ts`:
   - `POST /ai/voice-to-note`: Xom ovozli matndan JSON qaytaradi:
     ```json
     {
       "title": "Shifokor qabuli",
       "content": "Analiz natijalari va pasportni olish",
       "isChecklist": true,
       "items": ["Analiz natijalarini olish", "Pasportni olish"],
       "reminderAt": "2026-12-10T09:00:00+05:00"
     }
     ```
   - `POST /ai/assist`: Qayd ichidagi matn ustida amallar:
     - `summarize` — qisqartirish
     - `fix_grammar` — imlo va uslubni to'g'irlash
     - `to_checklist` — matnni checklistga aylantirish
     - `translate` — tarjima (UZ / RU / EN)
   - Kvota tekshiruvi: `free` foydalanuvchilar uchun kuniga masalan 5 ta so'rov, `pro` uchun cheksiz (yoki yuqori limit). Limit tugaganda `429` + `quota_exceeded` qaytarish.

### Android UI (`notes/`)
1. **Ovozdan aqlli qayd yaratish:** Ovoz matnga aylangach **"AI bilan tartiblash ✨"** tugmasi — avtomatik sarlavha, checklist va eslatma vaqtini to'ldirib beradi.
2. **Muharrir ichida AI menyusi (`✨ AI`):** Qisqartirish, Xatolarni tuzatish, Checklist qilish, Tarjima qilish (natijani ko'rib tasdiqlash / bekor qilish oynasi bilan).

---

## 3-bosqich: Obuna (Subscription / Freemium)

1. **Backend:**
   - `GET /auth/me` javobida `plan`, `ai_remaining_today`, `ai_daily_limit` qaytarish.
   - `POST /billing/verify-google-play` — Google Play Developer API orqali obuna tokenini tekshirib, `users.plan = 'pro'` ga o'tkazish.
2. **Android:**
   - Google Play Billing Library (`com.android.billingclient:billing-ktx`) qo'shish.
   - `PaywallSheet` / `ProSubscriptionScreen`: Bepul vs Pro imkoniyatlar jadvali, oylik/yillik obuna tugmalari.
   - Bepul limit tugaganda yoki Pro funksiyani bosganda `PaywallSheet` ochiladi.

---

## 4-bosqich (Ixtiyoriy): Eslatmalarni Backend va Web bilan sinxronlash
- `notes-backend` D1 bazasiga `reminder_at`, `reminder_repeat`, `reminder_alert_mode` ustunlarini qo'shib, Android va `notes-web` o'rtasida eslatmalarni ham sinxronlash.

# 1.3.0 (versionCode 13) chiqarish ro'yxati

## Sinovdan keyin, AAB yig'ishdan oldin
- [ ] Serverdan test kalitini o'chirish: `cd notes-backend; npx wrangler secret delete VOICE_TEST_KEY`
- [ ] Test kodi (`VOICE_TEST_KEY`, `isVoiceTestRequest`) olib tashlanadi. AAB ga kalit baribir kirmaydi (`bundleRelease` da bo'sh).
- [ ] Limitni 10 daqiqaga o'tkazish (D1 konsolida):
      `UPDATE app_settings SET value='6000' WHERE key='default_google_voice_tokens';`
      `UPDATE users SET voice_token_limit=6000 WHERE voice_token_limit=3000;`
- [ ] AAB: `cd notes; .\gradlew.bat :app:bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`

## Play Console (qo'lda)
- [ ] Avval **Internal testing** ga yuklash. Google bilan kirishni shu yerda tekshirish.
- [ ] Data safety: "Audio → Voice or sound recordings" va "Other user-generated content".
      Maqsad: App functionality. Uzatishda shifrlangan. Foydalanuvchi o'chirishni so'rashi mumkin.
- [ ] Maxfiylik siyosatiga quyidagi matnni qo'shish.

### Maxfiylik siyosati uchun matn
> Ovozli kiritishdan foydalansangiz, nutqingiz matnga aylantirish uchun telefoningizdagi
> nutqni tanish xizmatiga (odatda Google) yuboriladi. Bunday xizmat bo'lmagan qurilmalarda
> yozuv serverimiz orqali VoiceLab yoki Cloudflare xizmatiga yuboriladi.
> "Ovozli saqlash" bilan yozilgan audio qaydingiz bilan birga serverimizda saqlanadi.
> Qayd yoki audio o'chirilsa, fayl serverdan taxminan bir hafta ichida o'chiriladi.

## Ma'lum cheklovlar
- Eski ilova versiyasi ovozli blokni tanimaydi va qaydni tahrirlasa uni o'chirishi mumkin.
- AI yozish internetsiz ishlamaydi.
- Juda eski formatdagi qayd web'da tahrirlansa, bezagi yo'qoladi.

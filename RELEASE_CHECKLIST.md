# 1.3.0 (versionCode 13) chiqarish ro'yxati

## Sinovdan keyin, AAB yig'ishdan oldin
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

# Keyingi versiya (v15 dan keyingi) chiqarish tartibi (2026-12-24)
- [ ] `versionCode` 15 dan katta bo'lsin (Play bir xil raqamni ikki marta qabul qilmaydi).
- [ ] Avval server va web'ni joylash, keyin ilova. Eski ilova yangi server bilan ham ishlaydi.
      Yangi ilova eski server bilan: "Hisobni o'chirish" ishlamaydi, sessiya yangilanmaydi.
- [ ] Migratsiyani qo'lda ishlatish shart emas: `0009` dagi `install_milestones` jadvalini server o'zi yaratadi.
- [ ] Data safety: "App interactions" belgilangan bo'lsin (birinchi qayd yozilgan-yozilmagani o'lchanadi, matni emas).
- [ ] Play Console → App content → Data deletion: `https://notes.raximjonov.uz/delete-account.html`
- [ ] Internal testing'da haqiqiy telefonda: Google bilan kirish, telefon + web'da bir qaydni tahrirlash,
      eslatma (telefonni o'chirib-yoqib), test hisobni o'chirish.

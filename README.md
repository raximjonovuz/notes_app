# SmartNotes

**SmartNotes** (`com.raximjonov.smartnotes`) — offline-first Android ilovasi, Cloudflare Workers backend va Web ilovadan iborat zamonaviy qaydlar tizimi.

## Loyiha tuzilmasi

```text
AndroidStudioProjects/
├── notes/           # Android ilova (Kotlin, Jetpack Compose, Material 3, Room DB)
├── notes-backend/   # Backend API (Cloudflare Workers, D1, R2, Upstash Redis)
├── notes-web/       # Web ilova (notes.raximjonov.uz)
└── README.md
```

## Asosiy imkoniyatlar (Android)

- **Rich-Text muharrir:** Matn uslublari (Bold, Italic, Underline, Strikethrough), matn va fon ranglari, shrift o'lchami (`10–48sp`, qadam `2sp`, tanlangan matn yoki yangi matn uchun), checklist va avtomatik raqamlash (`1. `, `- ` → avtomatik tab va davom ettirish).
- **Eslatmalar va Budulnik:** Har bir qayd uchun kalendar + 24 soatlik 3D wheel soat tanlagich, *Bildirishnoma* / *Budulnik* rejimlari, takrorlanish (*Bir marta*, *Har kuni*, *Har hafta*), `AlarmManager` orqali aniq vaqtda ogohlantirish, *10 daqiqa keyin (Snooze)* va *Bajarildi* tugmalari, yon menyuda alohida **Eslatmalar** bo'limi.
- **Zamonaviy qidiruv:**
  - **Global qidiruv:** Ovozli qidiruv, filtr chiplari (*Barchasi*, *Bugun*, *Shu hafta*, *Rasmli*, *Saralangan*, *Qadalgan*), oxirgi qidiruvlar va natijalarda kalit so'zlarni ajratib ko'rsatish.
  - **Qayd ichida qidirish:** Joriy qayd ichida mosliklarni ajratish, `2 / 5` hisoblagich, Oldingi/Keyingi tugmalari va avtomatik skroll.
- **Sinxronizatsiya va xavfsizlik:** Offline-first Room DB (v13), Google Sign-In / Credential Manager, R2 orqali rasmlarni saqlash, 3-way merge sinxronizatsiya.
- **Ko'rinish va tillar:** Yorug', Qorong'i va Tizim mavzulari hamda O'zbek, Rus va Ingliz tillari.

## Ishga tushirish

### Android ilova
```powershell
cd notes
.\gradlew.bat :app:installDebug
```

### Unit testlar
```powershell
cd notes
.\gradlew.bat :app:testDebugUnitTest
```

### Backend (Cloudflare Workers)
```powershell
cd notes-backend
npm install
npx wrangler dev
```

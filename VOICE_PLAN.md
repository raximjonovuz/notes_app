# Ovoz funksiyasi: tuzatish rejasi (2026-12-16)

## Kelishilganlar
- Obuna keyinga qoldirildi. Limit faqat xarajatni nazorat qilish uchun.
- Web'da ovoz yozilmaydi, faqat eshitiladi.
- Bitta yozuv eng ko'pi 3 daqiqa.
- Kod qayta yozilmaydi, mavjudi tuzatiladi.

## Takliflar

### Ovozni matnga aylantirish
| Variant | Narx | O'zbek tili | Izoh |
|---|---|---|---|
| Cloudflare Whisper | Bepul: kuniga taxminan 214 daqiqa | Sifati sinalmagan | Serverga allaqachon ulangan |
| VoiceLab | Bepul: oyiga 20 daqiqa, har yozuv to'liq daqiqaga yaxlitlanadi | O'zbek xizmati, sinalmagan | Kalit ulangan |
| Telefonning o'z tanishi (Android) | Bepul | Rasmiy hujjatda o'zbekcha ko'rsatilmagan | Telefonda tekshirish kerak |
| Gemini | Bepul tarif bor | Sinalmagan | Bepul tarifda ma'lumot Google mahsulotlarini yaxshilashga ishlatiladi |

**Taklif:** 10 ta haqiqiy o'zbekcha yozuvni Whisper va VoiceLab'da solishtirib, asosiyini tanlaymiz. Ikkinchisi zaxira bo'ladi. Gemini'ni bepul tarifda ishlatmaymiz (shaxsiy qaydlar).

### Hajm
| Sifat | 3 daqiqa | 10 GB bepul joyga sig'adi | Bir foydalanuvchiga (200 MB, rasmlar bilan umumiy) |
|---|---|---|---|
| Hozirgi (96 kbit/s) | taxminan 2,2 MB | taxminan 4 600 yozuv | taxminan 90 |
| Taklif (32 kbit/s, mono, 16 kHz) | taxminan 0,7 MB | taxminan 14 000 yozuv | taxminan 270 |

32 kbit/s nutq uchun yetarli bo'lishi kerak; telefonda eshitib tasdiqlaymiz.
"AI yozish" rejimida audio saqlanmaydi, joy olmaydi.

## Bosqichlar

### 1. Ovoz yo'qolmasin
- AI xato bersa, yozuv saqlanib qoladi: qayta urinish yoki audio holida saqlash.
- Yozish paytida ekran o'chmaydi; ekran burilsa yozuv davom etadi.
- Ilovadan chiqilsa, yozuv to'xtatilib saqlanadi (fon xizmati qo'shilmaydi).
- Oynani yopishdan oldin tasdiq so'raladi.
- Serverga yuklash paytida yozilgan matn ustidan yozib yuborilmaydi; fayl ikki marta yuklanmaydi.
- Sinxronizatsiya audioli qaydda soxta konflikt chiqarmaydi.

### 2. Limit va hajm
- 3 daqiqalik chek: sanoq ko'rinadi, vaqt tugasa o'zi to'xtaydi.
- Server davomiylikni o'zi tekshiradi; bir vaqtdagi so'rovlar limitdan oshmaydi.
- Foydalanuvchiga "token" emas, "daqiqa" ko'rsatiladi.
- Yozuv sifati 32 kbit/s.
- O'chirilgan audio serverdan ham o'chadi.
- Audio fayllar telefonning Google zaxirasidan chiqariladi (yuklanmagan yozuv yangi telefonga o'tmaydi).

### 3. Matnga aylantirish
- Solishtirish sinovi va asosiy xizmatni tanlash.
- Uzoq yozuvda kutish vaqtini to'g'rilash.
- Xato xabarlari uch tilda, tushunarli.

### 4. Web (faqat eshitish)
- Audio blok buzilmaydi va rasmga aylanmaydi.
- Ijro tugmasi.

### 5. Sinov va chiqarish
- Migratsiyani xavfsiz qilish. Baza holati (2026-12-16): faqat 0001–0005 qayd etilgan; `users` da 0008 ustunlari allaqachon bor (server o'zi qo'shgan), `notes` da `background_color_key` yo'q (0006 ishlamagan). `migrations apply` 0008 da "duplicate column" bilan to'xtaydi.
- Telefonda sinov, release build.
- Maxfiylik siyosati va Play Data safety (ovoz tashqi xizmatga yuboriladi).
- Serverga joylash va Play'ga yuklash alohida ruxsat bilan.

### 6. Keyingi bosqich: aqlli buyruq
"Bugun soat 5 da uchrashuvim bor" → matn → AI vaqt va nomni ajratadi → foydalanuvchi tasdiqlaydi → eslatma qo'yiladi.

## Ma'lum cheklov
Play'dagi eski versiya audio blokni tanimaydi. Uni orqaga qarab tuzatib bo'lmaydi; yangilash xabari orqali kamaytiriladi.

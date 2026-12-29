# DefinitelyWakeUp — Pazar Araştırması ve GO/NO-GO Raporu

> Araştırma tarihi: 2026-07-12 · 174 web kaynağı, bulgular birden çok kaynakla çapraz doğrulandı
> Konsept: Görev (matematik / bulmaca / sert müzik + motivasyon konuşması) çözülmeden kapanmayan alarm uygulaması

---

> **29 Aralık 2026:** **Karar: yayımlanmayacak, çalışmalar durduruldu.** Aşağıdaki sonuç temmuzdan kalma. "Bağıran koç pazarda yok" bilgisi artık doğru değil; yeni bakış 10. bölümde.

## SONUÇ: ŞARTLI GO ✅ (koşullar aşağıda)

Kategori büyük, kanıtlanmış ve 2026'da bile yeni girişe açık — ama **orijinal konseptin
(matematik + bulmaca + yüksek ses) birebir Alarmy klonu olması** nedeniyle konsept revizyonu şart.
Kozumuz: **motivasyon konuşması / bağırma sesli uyandırma** — pazarda gerçek bir boşluk.

---

## 1. Pazar Büyüklüğü ve Kanıt

| Sinyal | Veri |
|---|---|
| Kategori lideri Alarmy (Delight Room) | **~$32-33M gelir (2025)**, +%36 YoY, %40+ kâr marjı, 110M+ indirme, 4M DAU, 97 ülkede #1 |
| Lider hâlâ büyüyor | 23B → 33.7B → 46B KRW (2023→2025) |
| Alarmy gelir yapısı | ~2/3 reklam + 1/3 abonelik; Premium $4.99-8.99/ay, $59.99/yıl |
| **Wayk — 2026 başarı kanıtı** | 3 kişilik ekip, VC'siz, ~2 haftalık build (Şub 2026): TikTok'ta 25M görüntülenme → **30 günde 100K+ indirme**, App Store #15; hard paywall $6.99-39.99 |
| Alarm uygulaması retention | Utility ortalamasının çok üstünde (günlük kullanım doğası gereği) — Alarmy DAU/MAU ~%30-57 |
| Yapısal değişim | **AlarmKit (iOS 26, 2025 sonu):** üçüncü parti alarmlara Apple Clock yetkileri geldi → iOS engeli kalktı, ama yeni rakip dalgası da başladı |

## 2. Rekabet Analizi

- **≥17 doğrudan rakip** (mission-alarm mekaniği "widely available"): Alarmy, Sleep as Android,
  I Can't Wake Up!, Challenges Alarm Clock, Walk Me Up, AMdroid, Wayk, Awake, AlarmK…
- **Alarmy'nin altındaki long tail zayıf ve bakımsız:** Kiwake 2021'den beri güncellenmemiş (ölü),
  I Can't Wake Up eski monetizasyon, Challenges orta seviye. Boşluk var.
- Head ASO terimlerinde ("alarm clock", "loud alarm") Alarmy + 8-10 yıllık klonlar kilitli →
  **mağaza aramasından keşfedilme şansı düşük; kanıtlanmış kanal TikTok** (Wayk: "neredeyse tüm
  çekiş TikTok'tan; Reddit ve X ihmal edilebilir").

### Özellik karşılaştırması: bizim liste vs piyasa

| Önerilen özellik | Piyasadaki durum | Farklılaşma değeri |
|---|---|---|
| Matematik (zorluk seviyeli) | Alarmy core özelliği (basit→ileri) | ❌ Sıfır |
| Basit bulmacalar | Alarmy, Challenges, herkes | ❌ Sıfır |
| Sert müzik / yüksek ses | Alarmy "loud ringtone" kütüphanesi, "Loud Alarm Clock – LOUDEST" | ❌ Düşük |
| **Motivasyon konuşması / bağırma sesi** | **Hiçbir büyük oyuncuda YOK.** Sadece küçük/ölü uygulamalar (Scold Alarm, Motiwake ~10K, Hyperea → 2024'te kaldırıldı) | ✅ **YÜKSEK — beyaz alan** |

**Kritik içgörü:** "Görev çöz + bağıran motivasyon koçu" kombinasyonu pazarda YOK ve TikTok'ta
"drill sergeant wake up" içeriği organik ilgi görüyor — bu bizim hem farkımız hem pazarlama kancamız.

### ⚠️ Lisans tuzağı
Gerçek ünlülerin konuşmalarını kullanan "Motivational Alarm Clock" (Eric Thomas, Kevin Hart,
Schwarzenegger sesleriyle) **Mart 2024'te Google Play'den kaldırıldı** — telif/lisans riski kanıtlanmış
ölüm sebebi. **Kural: yalnızca orijinal karakter sesleri** (seslendirme sanatçısı kaydı veya ticari
lisanslı TTS) — asla gerçek ünlü konuşması/sesi kullanma.

## 3. Kullanıcı Şikayetleri = Bizim Fırsatlarımız (Alarmy yorum madenciliği)

1. **"Alarm çalmıyor"** — #1 şikayet (Alarmy'nin her iki platformda buna özel destek makalesi var)
   → *"Her zaman çalar" güvenilirlik başlık özelliğimiz olmalı (kurulumda güvenilirlik sihirbazı/self-test)*
2. **"Reklamlar korkunç"** — buna da özel destek makalesi var → *Reklamsız konumlanma*
3. **Paywall creep** — eskiden $2 tek seferlikti, şimdi temel görevler $60/yıl arkasında → *Dürüst, basit fiyat*
4. **Şişkinlik** — uyku takibi, mikrofonla gece kaydı, "creepy" mesajlar → *Minimal: alarm + görev, başka hiçbir şey*
5. **27+ izin** (konum, kamera, mikrofon, cihaz yöneticisi) → *Minimum izin = güven + Play'in yeni pil uyarılarından kaçınma*

## 4. Teknik Fizibilite — STACK KARARI (bu uygulama için kritik)

**Bu uygulama için varsayılan stack'ten (RN+Expo) SAPMA öneriliyor → Native Kotlin (Android-first).**

Gerekçeler (hepsi doğrulanmış):
1. **Güvenilir alarm motoru iki platformda da ~%100 native iş:** Android'de AlarmManager.setAlarmClock() +
   USE_EXACT_ALARM + full-screen intent + mediaPlayback FGS + boot receiver + OEM pil katili aşma;
   iOS'ta AlarmKit + Live Activity + App Intents (Swift). RN sadece görev UI katmanını paylaştırır.
2. **RN alarm kütüphane ekosistemi 2025-26'da çöktü:** Notifee (tek ciddi kütüphane) **Nisan 2026'da
   arşivlendi**; expo-notifications'ta full-screen intent yok; diğerleri ölü/hobi seviyesi;
   AlarmKit RN wrapper'ları 0.x tek-maintainer.
3. **Piyasadaki hiçbir büyük alarm uygulaması RN değil** (Alarmy, Sleep as Android, Alarm Clock Xtreme — native).
4. **iOS'ta core mekanik OS seviyesinde zorlanamıyor:** AlarmKit'te sistem "Stop" butonu her zaman çalışır —
   "görevi çözmeden kapatamazsın" iOS'ta yalnızca yaklaşık olarak uygulanabilir (ikincil buton → uygulama açılır;
   görev çözülmezse takip alarmı). Android'de ise tam kontrol bizde (full-screen activity).
   **Ürünün özü Android'de tam, iOS'ta kısmi çalışıyor.**

**Plan:** v1 = Kotlin native Android (kullanıcının şablonuyla uyumlu). Android çekiş kanıtlarsa
v2 = Swift + AlarmKit iOS uygulaması (iOS 26 penetrasyonu: tüm iPhone'ların %79'u, Haziran 2026).

**Android teknik gereksinimler listesi (v1):**
- `USE_EXACT_ALARM` (alarm uygulaması ayrıcalığı — kurulumda otomatik verilir; Play Console'da
  core-function beyanı gerekir) + `AlarmManager.setAlarmClock()`
- Full-screen intent: `showWhenLocked` + `turnScreenOn` activity; Play Console FSI beyanı
- `mediaPlayback` tipli foreground service (çalma sırasında); Android 15: FGS'yi BOOT_COMPLETED'dan
  başlatma kısıtına dikkat
- `BOOT_COMPLETED` receiver ile alarm yeniden kurulumu
- OEM pil katilleri (Samsung/Xiaomi/Huawei): kurulumda kullanıcı-eğitimli muafiyet akışı
  (dontkillmyapp.com desenleri) — "güvenilirlik sihirbazı" olarak UX'e dönüştürülecek
- Kapatma direnci: geri tuşu yutan tam ekran activity, START_STICKY servis, kalıcı bildirim
  (force-stop/uninstall her zaman kazanır — bilinen sınır, Alarmy'de de aynı)

## 5. Politika Riski Değerlendirmesi

- **Apple 4.3(b):** Orijinal konsept (matematik+bulmaca) "indistinguishable from what's already widely
  available" tanımına girer — **yüksek ret riski**. Bağıran-koç imza mekaniği + güvenilirlik + minimalizm
  ile "meaningfully different experience" savunulabilir. (Alarm saatleri yasaklı listede değil;
  AlarmK ve ToDo Alarm 2026'da onay aldı — kategori hâlâ geçilebilir.)
- **Varyasyonlar:** "Matematik versiyonu / bağırma versiyonu / bulmaca versiyonu" olarak AYRI uygulamalar =
  Apple 4.3(a) + Google Repetitive Content'in ders kitabı ihlali. **Tek uygulama, çoklu görev modu**
  (+ ileride ses paketleri IAP) tek güvenli mimari.
- **Google Play:** tek farklılaşmış uygulama olarak risk düşük.

## 6. Monetizasyon Önerisi

- **Model:** Hard paywall (kurulum sonrası abonelik şart — Wayk modeli) veya kısa trial + hard paywall.
  Reklamsız (Alarmy'nin en nefret edilen yönüne karşı konumlanma).
- **Fiyat:** $4.99-6.99/ay · $19.99-29.99/yıl · lifetime $39.99 (hibrit). Kıyas: Wayk $6.99+/ay,
  Awake $19.99/yıl, Alarmy $59.99/yıl.
- Veri: hard paywall D35 dönüşümü %10.7 vs freemium %2.1 (RevenueCat 2026, 115K uygulama).
- RevenueCat entegrasyonu + paywall A/B testleri ayda 1.

## 7. Pazarlama Planı (özet — lansmanla eşzamanlı)

1. **TikTok = birincil kanal** (Wayk playbook'u, halka açık): "POV + gerçek tepki + uygulama iş başında",
   kısa ve ham; kurucu çeker, tutan hook'lar UGC üreticilerine dağıtılır. **Bağıran koç mekaniği doğası
   gereği video dostu — ürünün kendisi içerik.**
2. Play long-tail ASO: "alarm for heavy sleepers", "loud alarm" türevi ifadeler (klon isimli uygulamalar
   bu ifadelerin trafik taşıdığını kanıtlıyor); TR + EN metadata baştan.
3. İlk ekran görüntüsü: bağıran koç karakteri + "Görevi çözmeden susmaz" mesajı.
4. Reddit niş toplulukları (ADHD, heavy sleepers) — 30 gün gerçek katılım sonrası.

## 8. Gerçekçi Finansal Beklenti

- P50 (medyan senaryo): ilk yıl <$1K/ay — kategori normali.
- TikTok'ta 1+ viral video yakalanırsa: Wayk şablonu $10K+/ay'a 30 günde çıkılabildiğini gösteriyor.
- Kategori tavanı: Alarmy $33M/yıl (13 yılda, bootstrap).
- 60 gün kuralı geçerli: lansman + 60 günde sinyal yoksa bakım moduna al.

## 9. GO Koşulları (onaylanan karar)

1. ✅ **Tek uygulama, çoklu görev modu** — varyasyonlar ayrı uygulama OLMAYACAK
2. ✅ **İmza özellik: motivasyon koçu / bağırma sesli uyandırma** (orijinal karakter sesleri;
   ünlü sesi/konuşması asla) + matematik & bulmaca destekleyici modlar
3. ✅ **Güvenilirlik + reklamsızlık + minimalizm** konumlanması (Alarmy şikayetlerinin tersi)
4. ✅ **v1 = Kotlin native Android** (bu uygulamaya özel stack istisnası — gerekçe Bölüm 4);
   iOS v2 = Swift + AlarmKit, Android çekişe bağlı
5. ✅ Hard paywall + RevenueCat; TikTok içerik planı lansmandan önce hazır
6. ✅ Play kapalı testi geliştirmenin OLABİLDİĞİNCE erken aşamasında başlatılır (~3 haftalık saat)

---

## 10. Yeniden bakış (29 Aralık 2026)

Proje sahibi "yayımlanmaya değer mi" diye sordu. Benzer uygulamaların Google Play sayfaları bugün okundu. İndirme sayısı, sayfanın içindeki kesin sayıdır ve bütün dünyayı kapsar.

### Bağıran karakterli alarmlar: temmuzdaki boşluk doldu

| Uygulama | Mağazaya çıkışı | İndirme | Ne yapıyor | Fiyat |
|---|---|---|---|---|
| Angry Rise | 4 Ağustos 2026 | 42 | 7 seslendirilmiş karakter, 5 öfke düzeyi, 6 dil (Türkçe yok), internetsiz, reklamsız, 2 karakter ücretsiz | Tek seferlik 1,99–2,99 $ |
| Angry Alarm Clock | 18 Haziran 2026 | 88 | 2 karakter, erteledikçe kızıyor | Tek seferlik 1,99 $ |
| Drill Sergeant Wake Up Alarm | 10 Temmuz 2026 | 195 | Çavuş bağırıyor, sözü yüksek sesle söyleyince ya da 3 soru çözünce susuyor | Reklamlı |
| WakeYa | 4 Ağustos 2026 | 13.124 | Yapay zekâ ile canlı konuşma, 6 karakter (çavuş ve koç dahil), sayfasına göre 97 dilde görüşme; mağazada Türkçe adı var | 9,99–59,99 $ |
| Toxic Coach | 13 Kasım 2026 | 13.453 | 4 karakter, görev bitmeden susmuyor (sallama, matematik, yazma, barkod, yürüme, fotoğraf) | Abonelik ya da tek ödeme, en çok 39,99 $ |

Planladığımız ürünün (karakterli, internetsiz, reklamsız, tek ödemeli) en yakın benzeri Angry Rise. Yaklaşık beş ayda 42 kez indirilmiş.

### Görevli alarmların geneli

- Alarmy: 50 milyon+ indirme, 2,2 milyon değerlendirme.
- Wayk: 13 Nisan 2026'dan beri 494.017.
- Bakılan 19 uygulamanın 17'si 2026'da çıkmış. Bunların ortancası 535 indirme; dokuzu 1.000'in altında, sekizi 5.000'in üstünde. Örnek, mağaza aramasında öne çıkanlardan seçildi; hiç görünmeyenler sayılmadı, gerçek ortanca daha düşük olabilir.
- CleverAlarm bütün görevleri ücretsiz veriyor.

### Bizde olan ve olmayan

- Var: çalışan alarm motoru, 3 görev, çizgi karakter, iki dil, internetsiz ve hesapsız kullanım.
- Yok: koçun sesi. Bugün "koç" yalnız ekrandaki balonda yazıyla konuşuyor, hoparlörden melodi çalıyor. Seslendirme, kullanım izni ve kayıtlar yapılmadı.
- Yok: gerçek telefonda deneme, iPhone sürümü.
- Yılda 10–20 bin TL için kabaca 3.500–14.200 kurulum gerekiyor (denetim raporu, 199,99 TL ve %1–2 satın alma varsayımı).

### Öneri: yayımlanmasın

- Temmuzda GO diyen iki sebepten biri (bağıran koç kimsede yok) ortadan kalktı; öbürü (kısa video ile tanıtım) sürekli video çekmeyi gerektiriyor.
- Ses denemesi tutsa bile sorun çözülmüyor: sesi zaten olan ve ucuz satılan Angry Rise bulunamıyor.
- Kısa video olmadan yılda 10 bin TL'ye ulaşma olasılığı için tahmin %10–15. Bu bir yargıdır, ölçüm değildir.
- Karşı görüş: Toxic Coach altı haftada 13 bin indirildi, yani fikre istek var. Nasıl tanıtıldığı bulunamadı.
- Yeniden açmayı düşündürecek şey: düzenli kısa video çekecek birinin olması.

**Karar (proje sahibi, 29 Aralık 2026): yayımlamaya değmez. Çalışmalar durduruldu.**

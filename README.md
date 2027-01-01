# Günlük Görev Kilidi (Android)

Günlük vazifeler (varsayılan olarak **30 dk Kur'an-ı Kerim**, **30 dk Tefsir**, **Günlük Vird**) tamamlanana kadar her kilit açılışında hatırlatma yapan ve **"Hayır"** dendiğinde yerel VPN üzerinden internet trafiğini tamamen kesen çevrimdışı Android uygulaması.

> Not: Android 10 ve sonraki sürümlerde uygulamaların Wi-Fi anahtarını doğrudan kapatması sistem tarafından engellidir. Bu uygulama **yerel VPN tüneli (`VpnService`)** açarak hem Wi-Fi hem mobil veri trafiğini sıfırlar. Uygulamanın kendi içinde **`INTERNET` izni yoktur**, reklamsızdır ve hiçbir veriyi dışarı göndermez.

---

## Bilgisayarsız APK Alma (GitHub Actions ile ~3 dakika)

Android Studio kurmana gerek yoktur. Ücretsiz bir GitHub hesabıyla APK'yı bulutta derleyip indirebilirsin:

1. **GitHub'da yeni depo (repository) aç:**
   * [github.com/new](https://github.com/new) adresine gir.
   * Bir isim ver (ör. `gunluk-gorev-kilidi`). İstersen **Private (Gizli)** seçebilirsin.
   * `Create repository` butonuna bas.

2. **Bu klasördeki dosyaları depoya yükle:**
   * **Yöntem A (Bilgisayarda Git varsa — en temiz yol):**
     Bu ZIP'i bir klasöre çıkartıp o klasörde terminali aç ve şu komutları çalıştır:
     ```bash
     git init
     git add .
     git commit -m "Ilk surum"
     git branch -M main
     git remote add origin https://github.com/KULLANICI_ADIN/gunluk-gorev-kilidi.git
     git push -u origin main
     ```
   * **Yöntem B (Sadece tarayıcıdan yükleyeceksen — önemli ipucu):**
     Tarayıcıdan sürükle-bırak yaparken `.github` gibi nokta ile başlayan gizli klasörler bazen atlanabilir.
     * Önce diğer dosya ve klasörleri (`app`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `README.md`) `Add file > Upload files` ile yükle ve commit et.
     * Sonra `Add file > Create new file` diyerek dosya adı kutusuna tam olarak şunu yaz:
       `.github/workflows/build-apk.yml`
     * ZIP içindeki `build-apk.yml` dosyasının metnini yapıştırıp `Commit changes` de.

3. **APK'yı indir:**
   * GitHub'da deponun üst menüsünden **Actions** sekmesine gir.
   * **Build Android APK** iş akışı otomatik başlar (başlamazsa soldan seçip `Run workflow` de).
   * Yeşil tik yandığında (genellikle 2–4 dakika sürer) çalışmaya tıkla.
   * En alttaki **Artifacts** bölümünden **`GunlukGorevKilidi-APK`** dosyasını indir.
   * İnen zip'in içindeki **`app-debug.apk`** dosyasını telefonuna atıp kur.

---

## Kurulum Sonrası Telefonda Yapılacak Ayarlar

1. Uygulamayı aç ve **Gerekli İzinler** kartındaki 4 izni ver:
   * **Bildirim izni**
   * **Üstte gösterme izni** (kilit açılışında ekranın otomatik öne gelmesi için şart)
   * **Pil kısıtlamasız çalışma**
   * **Yerel VPN izni**
2. **Realme / OPPO / Xiaomi / Huawei** gibi agresif pil tasarrufu olan telefonlarda ek olarak:
   * Ayarlar > Uygulamalar > **Günlük Görev Kilidi** > **Pil kullanımı** > *Arka plan etkinliğine izin ver*.
   * Aynı menüde varsa **Otomatik başlatma (Auto-launch)** seçeneğini aç.
   * Son uygulamalar ekranında uygulama kartını aşağı çekip/menüden **Kilitle** seçeneğini aktif edebilirsin.

---

## Özellikler

* **Varsayılan görevler:** 30 dk Kur'an-ı Kerim, 30 dk Tefsir, Günlük Vird.
* **Görev yönetimi:** Yeni görev ekle, sil veya varsayılanlara dön.
* **Her kilit açılışında soru ekranı:** "Evet, bugünlük görevlerimi yaptım" diyene kadar her ekran kilidi açıldığında tekrar sorar.
* **Yerel VPN internet kesici:** "Hayır" dendiğinde Wi-Fi ve mobil veri internet trafiğini engeller. Normal telefon aramaları, SMS ve telefondaki çevrimdışı uygulamalar (ör. Kur'an-ı Kerim uygulaması) çalışmaya devam eder.
* **Ayarlanabilir sıfırlama saati:** Varsayılan `00:00`'dır; istersen ana ekrandan başka bir saat (ör. `04:00`) seçebilirsin.
* **Günlük seri sayacı:** Üst üste kaç gün görevlerini tamamladığını takip eder.
* **Yeniden başlatma koruması:** Telefon kapanıp açıldığında takip servisini otomatik başlatır.
* **Sıfır takip, sıfır internet izni:** Tamamen cihaz içinde çalışır.

## Android Studio ile Derlemek İstersen

Klasörü Android Studio'da açıp Gradle senkronizasyonu tamamlandıktan sonra üst menüden `Build > Build Bundle(s) / APK(s) > Build APK(s)` adımını izlemen yeterlidir.

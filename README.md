# Ders Videosu Stüdyosu — Çevrimdışı Android APK Projesi

Samsung Galaxy Tab S9 FE (ve diğer Android 8.0+ tabletler) için hazırlanmış, **internetsiz (çevrimdışı)** çalışabilen tek paket Android APK projesidir.

## Neler İçerir?
- **Açılış Ekranı (`index.html`)**: Tek uygulamada **Uzun Video Stüdyosu (16:9)** ve **Shorts Stüdyosu (9:16)** seçenekleri.
- **Ana Menüye Dönüş**: Her iki stüdyonun içindeki **Ana Menü** butonu veya tabletin geri hareketiyle (kayıt devam ediyorsa / indirilmediyse onay alarak) ana menüye dönüş.
- **Tam Çevrimdışı PDF & Font Desteği**: `pdf.js 3.11.174` (`pdf.min.js` + `pdf.worker.min.js`) ve `Poppins` Türkçe yazı tipleri APK içine yerel olarak gömülüdür.
- **Sorunsuz Tablet Donanımı**: Kamera, mikrofon, PDF/resim çoklu dosya seçimi, S-Pen avuç içi reddi (`Kalem Modu`), ekranın kayıt sırasında kapanmaması (`KeepScreenOn`) ve büyük video dosyalarını bellek taşması olmadan doğrudan **İndirilenler (Downloads)** klasörüne parça parça kaydetme.
- **Otomatik Bulut APK Derleme**: Bilgisayara Android Studio kurmadan GitHub Actions ile otomatik `.apk` üretimi.

---

## Adım 1: GitHub'a Yükleme (Android Studio veya Git Gerekmez)

1. [github.com](https://github.com) hesabınıza giriş yapın.
2. Sağ üstten **`+`** simgesine → **New repository** (Yeni depo) seçeneğine tıklayın.
3. Depo adı olarak örneğin `ders-studyo-apk` yazın.
   - Görünürlük olarak **Private** (Gizli) seçebilirsiniz; GitHub Actions gizli depolarda da ücretsiz çalışır.
   - *"Add a README file"* kutusunu **işaretlemeyin** (boş depo olsun).
4. **Create repository** butonuna tıklayın.
5. Açılan sayfada **"uploading an existing file"** bağlantısına tıklayın.
6. Bilgisayarınızda şu klasörü açın:
   `C:\Users\user\.gemini\antigravity\scratch\ders-studyo-apk`
7. Klasörün içindeki **tüm dosya ve klasörleri** (`Ctrl + A` ile `.github`, `app`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `.gitignore`, `README.md` dahil hepsini) seçip tarayıcıdaki yükleme alanına sürükleyip bırakın.
   - *(Toplam ~24 küçük dosya olduğu için tek seferde yüklenir.)*
8. Yükleme tamamlanınca alttaki yeşil **Commit changes** butonuna tıklayın.

> **Önemli Kontrol (`.github` klasörü):** Yükleme sonrasında depo ana sayfasında `.github` klasörü görünmüyorsa (bazı tarayıcılar nokta ile başlayan klasörleri atlayabilir):
> 1. Depoda **Add file → Create new file** tıklayın.
> 2. Dosya adı kutusuna tam olarak `.github/workflows/build-apk.yml` yazın.
> 3. Bilgisayarınızdaki `ders-studyo-apk\.github\workflows\build-apk.yml` dosyasını Not Defteri ile açıp içeriğini kopyalayıp yapıştırın ve **Commit changes** deyin.

---

## Adım 2: Otomatik APK Derleme ve İndirme

1. GitHub deponuzun üst menüsünden **Actions** sekmesine tıklayın.
2. **"Ders Stüdyosu APK Derle"** adlı iş akışının otomatik başladığını göreceksiniz.
   - Başlamadıysa soldan **"Ders Stüdyosu APK Derle"** → sağdan **Run workflow** → yeşil **Run workflow** butonuna tıklayın.
3. İşlemin tamamlanıp **yeşil tik (`✓`)** olmasını bekleyin (genellikle **2–4 dakika** sürer).
4. Tamamlanan satıra tıklayın ve sayfanın en altındaki **Artifacts** bölümüne inin.
5. **`Ders-Studyosu-APK`** bağlantısına tıklayarak `.zip` dosyasını indirin.
6. İnen `.zip` dosyasını açın; içindeki **`Ders-Studyosu.apk`** dosyasını çıkarın.

---

## Adım 3: Samsung Tab S9 FE Tablete Kurulum

1. `Ders-Studyosu.apk` dosyasını tabletinize aktarın (USB kablosu, Quick Share, Google Drive veya doğrudan tabletin Chrome/Samsung Internet tarayıcısından GitHub Actions'a girerek indirebilirsiniz).
2. Tablette **Dosyalarım (My Files)** uygulamasını açıp `Ders-Studyosu.apk` dosyasına dokunun.
3. *"Güvenliğiniz için telefonunuz bu kaynaktan bilinmeyen uygulamaları yüklemeye izin vermiyor"* uyarısı çıkarsa **Ayarlar**'a dokunup **Bu kaynaktan izin ver** anahtarını açın, geri dönüp **Yükle**'ye dokunun.
4. Uygulamayı (**Ders Stüdyosu**) ilk açtığınızda **Kamera** ve **Mikrofon** izinlerine **"Uygulamayı kullanırken izin ver"** deyin.

---

## Samsung Tab S9 FE Kullanım İpuçları

- **İnternetsiz Kullanım**: Uçak modunda veya Wi-Fi kapalıyken bile PDF/resim açabilir, çizim yapabilir ve video kaydedebilirsiniz.
- **Videolar Nereye Kaydedilir?**: Kayıt bitince **Videoyu indir** (ve uzun videoda **Bölümleri indir (.txt)**) butonuna bastığınızda dosya doğrudan tabletin **İndirilenler (`Downloads`)** klasörüne kaydedilir ve **Galeri / Dosyalarım** içinde anında görünür.
- **S-Pen Desteği**:
  - Üst/yan menüden **Kalem Modu: Açık** yaptığınızda S-Pen ile yazarken eliniz/parmağınız tahtayı yalnızca kaydırır ve yakınlaştırır (avuç içi izi oluşmaz).
  - S-Pen üzerindeki yan tuşa basılı tutarak anlık silgi kullanabilirsiniz.
- **Tam Ekran**: Stüdyo içindeki **Tam Ekran** butonu tabletin üst durum çubuğunu ve alt gezinme çubuğunu gizleyerek daha geniş çalışma alanı sağlar (ekran kenarından kaydırarak geçici olarak açabilirsiniz).
- **Güncelleme Notu**: İleride HTML dosyalarını güncelleyip GitHub Actions üzerinden yeni bir APK derlerseniz, yeni APK'yı kurmadan önce tabletteki eski `Ders Stüdyosu` uygulamasını kaldırıp yenisini kurmanız gerekebilir (her GitHub derlemesi yeni bir geçici debug imzası kullanır).

---

## Proje Klasör Yapısı

```text
ders-studyo-apk/
├── .github/workflows/build-apk.yml      # Otomatik APK derleyen GitHub Actions dosyası
├── build.gradle.kts                     # Proje seviyesi Gradle ayarları
├── settings.gradle.kts                  # Modül tanımı
├── gradle.properties                    # Gradle bellek ve AndroidX ayarları
├── README.md                            # Bu kurulum ve kullanım rehberi
└── app/
    ├── build.gradle.kts                 # Uygulama SDK ve bağımlılık ayarları
    └── src/main/
        ├── AndroidManifest.xml          # Kamera, mikrofon ve aktivite tanımları
        ├── java/com/dersstudyo/app/
        │   └── MainActivity.kt          # WebViewAssetLoader, dosya seçici, izinler ve İndirilenler köprüsü
        ├── res/                         # Uygulama ikonu, tema ve Türkçe uygulama adı
        └── assets/
            ├── index.html               # Ana menü (Uzun Video / Shorts seçimi)
            ├── uzun.html                # Uzun Video Stüdyosu (16:9)
            ├── shorts.html              # Shorts Stüdyosu (9:16)
            └── vendor/
                ├── android-bridge.js    # Android parça parça kaydetme & tam ekran köprüsü
                ├── pdfjs/               # Yerel pdf.js (pdf.min.js + pdf.worker.min.js)
                └── fonts/               # Yerel Poppins fontları (latin + latin-ext)
```

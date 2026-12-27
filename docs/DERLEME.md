# Android derlemesi

## Gereksinimler

JDK 17, Python 3.11, Android SDK Platform 35, Build Tools 35.0.0 ve internet erişimi gerekir. Gradle Wrapper 8.10.2 proje içindedir. SDK konumunu ANDROID_HOME ile belirtin veya Android Studio’da proje kökünü açın. Anahtarları ve local.properties dosyasını depoya eklemeyin.

Linux ve macOS için depo kökünde çalıştırın.

```sh
chmod +x gradlew
./gradlew :app:assembleDebug
```

Windows için PowerShell üzerinde çalıştırın.

```powershell
.\gradlew.bat :app:assembleDebug
```

Hata ayıklama paketi `app/build/outputs/apk/debug/app-debug.apk` yolunda oluşur. İlk çalıştırmada Google Maven, Maven Central, Gradle ve Python paketlerine erişim gerekir.

## Dağıtım

1. Android Studio içinde **Build → Generate Signed App Bundle or APK → APK** yolunu izleyin.
2. Kendinize ait bir imza anahtarı oluşturun veya mevcut anahtarınızı seçin. Anahtarı ve parolayı güvenli bir yerde yedekleyin.
3. Release varyantını seçin. Komut satırındaki `./gradlew :app:assembleRelease` özel imzalama ayarları olmadan imzasız APK üretir.
4. İmzayı Android Build Tools içindeki `apksigner verify --verbose --print-certs DOSYA.apk` ile kontrol edin. Paketi temiz kurulumda ve uygun eski sürüm üzerinde deneyin.
5. Yayımladığınız APK ile aynı kaynakları etiketleyin. GitHub Releases içinde APK’yı ve SHA-256 değerini paylaşın.

**İmza sürekliliği** — Hazırlanan 1.0 APK, özel 2.4 paketiyle aynı geliştirme anahtarını kullanır. İmza anahtarı depoda yoktur. Uzun vadeli genel dağıtım için ilk herkese açık paketi kendi denetiminizdeki anahtarla imzalayın. Farklı anahtar kullanırsanız eski kurulumu doğrudan güncelleyemezsiniz. Önce yedek alın. Android her güncellemede aynı imzayı ve artan versionCode değerini bekler.

## GitHub Actions

İş akışı Python testlerini, çeviri denetimini ve debug derlemesini çalıştırır. İmza anahtarı istemez, sürüm yayımlamaz. ZIP içindeki .github dizininin repoya girdiğini kontrol edin.

# Testler

## Otomatik kontroller

Depo kökünde Python 3.11 ile çalıştırın.

```sh
python -m pip install requests==2.34.2 beautifulsoup4==4.15.0
python scripts/check_locales.py
python -B tool_test.py
python -B preview_test.py
```

Çeviri kontrolü temel dizilerin genişliğini, 19 JSON dosyasının anahtarlarını, boş değerleri ve doğrudan yazılmış Türkçe menü etiketlerini tarar. Çeviri kalitesini veya model yanıtlarının dilini ölçmez.

Kotlin kontrolleri, Android emülatörü gerektirmeyen bağımsız JVM programlarıdır. Derlenen uygulama sınıflarını içeren JAR, org.json 20240303, jsoup 1.18.3 ve app/build.gradle.kts içindeki dört CommonMark JAR’ını TEST_CP içine ekleyin. Kotlin 2.1.20, JDK 17+, Python 3, Bash ve bir C derleyicisi gerekir. Transfer testi küçük bir örnek C programı derler.

```sh
TEST_CP="code.jar:json.jar:jsoup.jar:$(echo commonmark*.jar | tr ' ' ':')" bash scripts/jvm-tests.sh
```

## Cihazda sürüm öncesi

- [ ] Temiz kurulumda sağlayıcı tanımlamadan web ajanı oluşturun. Uygulamayı yeniden açın ve kayıtlı seçimi denetleyin.
- [ ] Model bağlantısı kaydettikten sonra web ajanına geçin. Dosya ve akıl yürütme seçenekleri gizlenmeli. Kullanım ekranında model isteği oluşmamalı.
- [ ] Model kullanan bir ajanla dosya eklemeyi ve web erişimini kapatmayı deneyin.
- [ ] Çevrimdışıyken, arama engellendiğinde ve mikrofon izni reddedildiğinde geri dönüşü kontrol edin.
- [ ] Projeyi ZIP olarak yedekleyin. Eski 2.4 imzasıyla uyumlu test paketinde güncelleme sonrasında dosyaları kontrol edin.
- [ ] Koyu ve açık tema, büyük yazı boyutu, sağdan sola diller ve seslendirmeyi gerçek cihazda deneyin.
- [ ] İmzalı APK’yı doğrulayın. Gizli dosya veya anahtarları yayın arşivine eklemeyin.

## 1.0 için yapılan kontroller

Gradle 8.10.2, JDK 21 ve Android SDK 35 ortamında `:app:assembleDebug` ve `:app:packageRelease` başarıyla tamamlandı. Yedi JVM test programı, Python araç ve önizleme testleri ile çeviri denetimi geçti. JVM testleri için uygulama JAR’ı yerine `app/build/tmp/kotlin-classes/debug` dizini de kullanılabilir. Gradle 9’a geçmeden önce kullanım dışı API uyarıları ele alınmalıdır. Gerçek cihaz denetimleri ayrıca yapılmalıdır.

# Ajanlar ve projeler

## Model olmadan arama

Ajan profilinde **Modelsiz web araması** anahtarını açın. Kaydedilmiş bir sağlayıcınız olsa bile bu ajan sohbet modelini çağırmaz. Web araması sonuçları listeler. Derin araştırma ilk üç kaynağı okumayı dener. Model özeti üretilmez. Kaynaklar kendi dilinde görünebilir.

| Seçim | Davranış |
|---|---|
| Otomatik | Bing araması, uygun sorularda haber akışları ve gerektiğinde Vikipedi |
| Bing | Bing web sonuçları ve RSS desteği |
| Vikipedi | Ansiklopedi araması |
| Tavily | Ajan profiline girilen anahtarla temel arama. Servis kotası geçerlidir. |
| Kapalı | Yalnızca model kullanan ajanlarda web araçlarını kapatır |

Örnek olarak “100 dolar kaç TL” veya “Ankara hava durumu” yazın. Uygun sorgularda uygulama Frankfurter veya Open-Meteo servisine başvurur. Kurlar tarihli referans değerleridir. Banka alış ve satış fiyatları değişebilir. Bağlantı sorunu olduğunda arama sonuçları gelebilir. Arama servisinin doğrulama istemesi ve bazı sitelerin içerik vermemesi mümkündür.

## Model ile sohbet

Modelsiz seçeneğini kapatın. Sağlayıcıyı, sunucu adresini ve model kodunu doğrulayın. Sistem talimatını ve araştırma sınırını ajan profilinden düzenleyin. Bir milyon token, ayar alanının üst sınırıdır. Sağlayıcının sınırları geçerlidir. Ücret hesabı için bir milyon giriş ve çıkış tokeninin USD fiyatlarını ayrı girin.

## Projeler

Proje kartına dokunun ve **Proje dosyaları** ile dizini açın. Önizleme yerel bir HTTP sunucusu kullanır. Proje ekranında **Sunucuyu durdur** ile kapatın. Bir ajan veya proje kartına uzun basarak düzenleme ve silme menüsünü açabilirsiniz.

Termux bağlantısı Android RUN_COMMAND servisiyle çalışır. SSH gerekmez. Termux içinde Python kurun, dış uygulamalardan komut çalıştırmaya izin vermeyi seçerseniz `~/.termux/termux.properties` dosyasında `allow-external-apps=true` ayarlayıp `termux-reload-settings` çalıştırın. Android komut iznini sadece güvendiğiniz uygulamalara verin. İşiniz bitince izni kapatabilirsiniz.

Derleme projenin bir kopyasında yapılır. APK için uyumlu JDK, Gradle, Android SDK ve cihaz mimarisine uygun derleme araçlarını ayrıca kurmanız gerekir. Komutları ve dosyaları tek tek inceleyin. Dosya aktarımının başarılı olması üretilen kodun güvenilir olduğunu göstermez.

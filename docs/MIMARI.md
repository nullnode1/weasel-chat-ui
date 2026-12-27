# Kod yapısı

Android kaynakları `app/src/main/java/app/weasel/` altında bulunur. Android uygulama kimliği ile Kotlin paket adının farklı olması bilinçli bir uyumluluk tercihidir.

| Dosya | Sorumluluk |
|---|---|
| Main.kt, Navigation.kt, Panels.kt | Ekran yaşam döngüsü, gezinme, mesaj gönderme |
| Studio.kt, AgentOptions.kt | Ajan ve proje formları |
| AgentMode.kt | Profil türü, motor adı doğrulaması ve kullanılabilir modlar |
| Research.kt, Queries.kt, News.kt | Arama, kaynak değerlendirme, model istekleri |
| Direct.kt, LinkPolicy.kt | Kur ve hava durumu sorguları, bağlantı denetimi |
| Original.kt, python/mobile.py | Android ile gömülü Python arasındaki çağrılar |
| Planner.kt, Explorer.kt | Proje görevleri, dosya gezgini ve editör |
| Bridge.kt, Transfer.kt, Artifacts.kt | Termux, veri aktarımı, çıktı dosyaları |
| Vault.kt, Personal.kt, Stats.kt | Yerel anahtarlar, tercihler, kullanım |
| Conversation.kt, Speech.kt, VoiceBars.kt | Konuşma tanıma, seslendirme ve ses göstergesi |

## Ajan akışı

Profilin webOnly alanı seçiliyse kayıtta sağlayıcı ve model temizlenir. Otomasyon devre dışı kalır. Tanınmayan eski motor adları auto değerine döner. Main, Research nesnesini model olmadan başlatır. Araştırma katmanı uygun doğrudan API sorgularını ve web okumayı model isteğinden önce ele alır.

## Dil ekleme

Languages.kt içindeki Türkçe temel sıra ile diğer dillerin sütunları eşleşmelidir. Ek metinler `app/src/main/assets/locale/1.json` ile `19.json` arasındadır. Anahtarlar Türkçe, değerler hedef dildedir. Var olan sıra numaralarını değiştirmeyin. Yeni dil için karşılama, ses etiketi, mikrofon dili ve Python dil listelerini de kontrol edin. Dil testini çalıştırın.

# WeaselUI 1.0

Android için ajan tabanlı sohbet, web araştırması ve proje çalışma alanı. Bir model bağlayabilir veya yalnızca internette arama yapan bir ajan oluşturabilirsiniz. Android 8.0 ve üzeri, ARM64, ARMv7 ve x86_64 desteklenir.

> **Bu uygulamayı kim geliştirdi?**
>
> Projenin fikirleri, ürün kararları ve özellik talepleri proje sahibine aittir. Proje sahibi uygulamayı cihazında deneyip sorunları bildirdi ve geliştirmeye yön verdi. WeaselUI için yazılan özgün uygulama kodunu, arayüzü, entegrasyonları, testleri ve bu belgeleri OpenAI’ın yapay zekâ kodlama asistanı **ChatGPT / Codex** hazırladı. Proje sahibi kendisini bu kodun yazarı olarak tanıtmıyor.
>
> Uygulama, mevcut [Weasel Research](https://github.com/nullnode1/weasel-research) kodundan ve açık kaynak kütüphanelerden yararlanır. Bu bileşenlerin emeği kendi yazarlarına aittir. [Kaynaklar ve lisanslar](docs/KAYNAKLAR.md)

Proje sahibinin bildirdiği oturum etiketi **GPT 6.3 Astra · Medium effort**. Bu etiket ve efor düzeyi bağımsız olarak doğrulanamadı.

## İlk kullanım

1. GitHub Releases bölümünden yayımlanan APK’yı yükleyin veya [kaynaktan derleyin](docs/DERLEME.md).
2. **Ajanlar → Ajan oluştur** ekranında ad girin. İsterseniz bir fotoğraf seçin.
3. **Modelsiz web araması** açıksa arama motorunu seçip **Kaydet ve kullan** seçeneğine dokunun. Otomatik, Bing ve Vikipedi için model hesabı gerekmez. Tavily kendi API anahtarını ister.
4. Sohbet ve dosya işlemleri için bu seçeneği kapatın. Sağlayıcı bağlayın, model kodunu doğrulayın ve ajanı kaydedin.
5. Sohbetin üstündeki ada dokunarak kayıtlı ajanlar arasında geçiş yapın.

## Neler yapılabilir?

- Web sayfalarını okuyun, haberleri tarayın, hava durumunu ve referans döviz kurlarını sorgulayın.
- Markdown tablolarını görüntüleyin, kodu kopyalayın ve sesli sohbet başlatın.
- Proje dosyalarını düzenleyin, ZIP olarak aktarın ve statik siteleri yerel olarak önizleyin.
- Uygun araçlar kuruluysa Termux ile onayladığınız komutları çalıştırın.
- Ajan bazında token tüketimini ve girdiğiniz fiyatlara göre tahmini maliyeti inceleyin.

**Gizlilik** — Modelsiz aramalar da cihazdan çıkar. Arama sorguları ilgili servise, model kullanan sohbetler seçilen sağlayıcıya gönderilir. Özel verileri göndermeden önce [güvenlik açıklamasını](SECURITY.md) okuyun.

## Belgeler

- [Kullanım ve arama seçenekleri](docs/KULLANIM.md)
- [Derleme ve imzalama](docs/DERLEME.md)
- [Kod yapısı ve çeviriler](docs/MIMARI.md)
- [Testler ve sürüm kontrol listesi](docs/TESTLER.md)
- [1.0 sürüm notları](CHANGELOG.md)

## Lisans

[GNU GPL v3](LICENSE). Yeniden dağıtırken kullanılan üçüncü taraf bileşenlerin lisanslarını koruyun.

# Güvenlik ve gizlilik

Lütfen güvenlik sorunlarını GitHub deposundaki özel güvenlik bildirimi özelliği açıksa oradan bildirin. Bu seçenek kapalıysa depo sahibiyle özel iletişim kurun. API anahtarı, özel sohbet, erişim belirteci veya çalışır saldırı ayrıntılarını herkese açık bir issue içine koymayın.

## Veri akışı

- Uygulama özel model sunucularına bağlanabilir. Sunucunun adresini ve sahibini kontrol edin. API anahtarları cihazda Vault üzerinden saklanır. Sağlayıcıya giden içerikler o sağlayıcının kurallarına tabidir.
- Web ajanı sorguları arama hizmetlerine iletir. Ziyaret edilen siteler IP adresini görebilir. Haber, hava durumu ve kur soruları ilgili veri servisine gönderilebilir. Tavily kullanıyorsanız sorgu ve Tavily anahtarınız o servise gider.
- Web verileri ve modelin ürettiği kod güvenilmeyen girdi olarak değerlendirilmelidir. Sayfa içeriği yanlış bilgi veya yönlendirici talimatlar içerebilir.
- Ses tanıma ve seslendirme cihazdaki hizmetlere bağlıdır. Bunlar ağ kullanabilir.
- Termux izni komutların Termux hesabıyla çalışmasına olanak verir. Komutlar dosyalara ve ağa erişebilir. Bir betiğin tüm içeriğini ve çağırdığı kodu kontrol etmeden çalıştırmayın.
- Önizleme sunucusunu işiniz bitince kapatın. Dışa aktarılan ZIP ve Markdown dosyalarını ayrıca koruyun. Uygulamayı kaldırmadan önce gerekli yedekleri alın.

Bu sürüm otomatik kontrollerden geçirilmiştir. Bağımsız güvenlik denetimi yapılmamıştır.

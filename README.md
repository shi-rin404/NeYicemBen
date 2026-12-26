# Ne Yicem?

Ne yiyeceğine karar vermekte zorlananlar için çevrimdışı kişisel yemek kütüphanesi.

## Çalıştırma

Projeyi Android Studio’da açın, Gradle eşitlemesini tamamlayın ve `app` yapılandırmasını Android 7.0 (API 24) veya üzeri bir cihazda çalıştırın. Derleme için projedeki Gradle Wrapper, JDK 25 ve Android SDK 37 kullanılır.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

## Kullanım

- **+** ile yemek ekle. Yalnızca isim zorunludur. Etiketleri virgülle, malzemeleri virgülle veya yeni satırla ayır.
- Listeden bir yemeğe dokunarak zorluğunu, etiketlerini, malzemelerini ve tarifini gör.
- Üst çubuktaki filtre menüsünde etiket, zorluk ve malzeme seçeneklerini işaretle. Yemek seçilen etiket ve malzemelerin tümünü, seçilen zorluklardan en az birini karşılamalıdır.
- Sağ alttaki **Seç** menüsünden **Rastgele seçim** ile güncel sonuçlar arasından bir yemek aç.
- Sol menüden **Ayarlar** ekranına ulaş ve cihazda veri saklama bilgisini gör.

## Mimari

```mermaid
flowchart TD
    Mic["Mikrofon izni ve AudioRecord"] --> V["TurkishSpeechInput · Vosk TR"]
    Model["APK içindeki Türkçe model"] --> V
    V -->|Plan metni| P["RecipeParser · Türkçe kurallar"]
    K["Klavye"] --> P
    P -->|Önizleme ve kullanıcı onayı| F["MealForm · yemek, öğün, zaman ve malzeme"]
    V -->|İsim veya tarif diktesi| F
    K --> F
    F -->|Kaydet| D["MealDatabase · SQLite"]
    D -->|Kayıtlı yemekler| A["MealLibrary · Compose"]
    A --> C["Filtre ve rastgele seçim"]
    A --> R["Dolabım · suggest"]
    H["Eldeki malzemeler ve zorluk"] --> R
    R -->|Eksik sayısı ve eşleşme oranı| T["Sıralı liste ve yemek detayı"]
    F -->|Miktarlar| N["estimate · kcal ve makrolar"]
    A -->|Tarif malzemeleri| N
    U["foods-tr.tsv · 58 gıda"] --> N
    A --> S["Ayarlar"]
    S -->|Gizlilik politikası| B["Harici tarayıcı"]
```

SQLite, `Meals`, `Tags`, `Ingredients`, `MealTags` ve `MealIngredients` tablolarını kullanır. Yemek ve ilişkileri tek işlemde kaydedilir. Liste, filtre ve seçim internet bağlantısı olmadan çalışır. Uygulama sunucuya veri göndermez, Android yedeklemeleri kapalıdır.

Plan önizlemesi kullanıcı onayına kadar formda kalır. Öğün ve zaman etiketlere, miktarlar malzeme satırlarına yazılır. Öneri sırası ve besin değerleri gerektiğinde tekrar hesaplanır. APK içindeki ses modeli ve gıda tablosu internetsiz çalışır. Ayarlar’daki [gizlilik politikası](https://shi-rin404.github.io/neyicem-privacy/) tarayıcıda açılır.

## Çevrimdışı mutfak özellikleri

- **+ → Planı sesle anlat.** Mikrofon izni verip “Dinleniyor…” yazısını bekle. “Yarın akşam tavuklu pilav yapayım, domates de var” dediğinde yemek adı tavuklu pilav, öğün akşam, zaman yarın, malzemeler tavuk, pirinç ve domates olarak önerilir. Klavyeyle de deneyebilirsin. **Forma ekle** mevcut adı ve miktarları korur. Öğün ve zaman normal etiket olarak kaydedilir. “Yarın” etiketi takvim tarihi değildir. Türkçe sözcükler, ekler ve yemek kalıplarıyla çalışan kurallar her cümleyi çözemez. Kaydetmeden önce alanları kontrol et.
- **Sürekli dikte.** Tarif alanında duraklayarak birden çok cümle söyle. Algılanan ifadelerin sonuna otomatik nokta eklenir. “Virgül”, “nokta”, “ünlem” ve “soru işareti” sesli komutları desteklenir. **Dikteyi bitir** son parçayı da işler. Ekranı kapatmak oturumu iptal eder.
- **Dolabım.** Malzemeleri virgülle ayır veya “Dolapta tavuk, domates ve biber var, ne yapabilirim?” yaz. En az bir ortak malzemesi olan kayıtlı tarifler, önce eksik çeşit sayısına, sonra ortak çeşit / gereken çeşit oranına göre sıralanır. Miktar yeterliliği kontrol edilmez. Zorluk düğmesine tekrar dokunmak seçimi kaldırır.
- **Besin tahmini.** Miktarı malzemenin önüne yaz. Örneğin 200 g tavuk ve 100 g pirinç iki ayrı satırda toplam yaklaşık 605 kcal verir. g, gr, gram, kg ve kilogram desteklenir. Bazı gıdalarda adet ağırlığı varsayılır (ör. yumurta 50 g, domates 120 g). Tarif toplamı porsiyon başına değildir. Miktarsız veya eşleşmeyen satırlar ayrıca gösterilir. Pişirme kaybı hesaba katılmaz.

### Model ve veri kaynakları

[Vosk Türkçe küçük model 0.3](https://alphacephei.com/vosk/models) APK içinde dağıtılır. Dosya ilk kullanımda özel uygulama dizinine açılır. Ses 16 kHz mono PCM olarak cihaz belleğinde işlenir. Ses dosyası yazılmaz, Android bulut tanıma servisi kullanılmaz. Model ZIP SHA-256 değeri 8c8d07cec1bce31add14967c16891c84152cdf76d391e33c08278119b9ea96e5.

[USDA FoodData Central SR Legacy](https://fdc.nal.usda.gov/download-datasets/) Nisan 2018 tablosundan 58 gıda seçildi. app/src/main/resources/foods-tr.tsv her 100 g için enerji (1008), protein (1003), karbonhidrat (1005) ve yağ (1004) ile FDC kimliğini ve kaynak tanımını içerir. Türkçe adlar yerel eşleştirmelerdir. Örneğin tavuk derisiz göğüs, pirinç kuru beyaz pirinç olarak hesaplanır. TürKomp verileri dahil edilmedi.

### Cihazda doğrulama

Uçak modunda ilk açılışı, izin reddini ve klavyeyle devam etmeyi dene. İzin verdikten sonra “Dinleniyor…” mesajını bekle. “İnternet kapalı, ses kaydediyorum” cümlesinde ilk sözcüğü kontrol et. İkinci cümleyi söyleyip dikteyi bitir ve son sözcüğü doğrula. Uygulamayı arka plana aldığında mikrofonun kapandığını kontrol et. Modeli sessiz PCM ile açan otomatik cihaz testi için bağlı cihazda gradlew.bat :app:connectedDebugAndroidTest çalıştır.

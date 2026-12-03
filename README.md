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
flowchart LR
    A[Compose kütüphane ve gezinme] --> B[Yemek formu ve detay]
    A --> C[Filtre ve rastgele seçim]
    A --> D[MealDatabase]
    D --> E[(Cihazdaki SQLite)]
```

SQLite, `Meals`, `Tags`, `Ingredients`, `MealTags` ve `MealIngredients` tablolarını kullanır. Yemek ve ilişkileri tek işlemde kaydedilir. Liste, filtre ve seçim internet bağlantısı olmadan çalışır. Uygulama sunucuya veri göndermez, Android yedeklemeleri kapalıdır.

# Markets OS — Android (المرحلة الأولى: الأساس المعماري)

نظام إدارة وتشغيل البقالات والميني ماركت الموجّه للسوق العراقي، مبني بـ **Kotlin + Jetpack Compose + Material 3** وفق **Clean Architecture + MVVM** مع فصل كامل لطبقة **`domain`** كـ **Pure Kotlin**.

## مخرجات المرحلة الأولى المكتملة
- تثبيت الهيكل المعماري النظيف (`ui/` ← `domain/` → `data/`) وحقن تبعيات يدوي واضح (`di/AppContainer.kt`).
- عقود مستودعات ومحوّلات طرفيات قابلة للاستبدال (`Repositories.kt`, `HardwareAndSystemPorts.kt`).
- قواعد دقة الأموال والكميات والتقريب والتحويل بين الدينار والدولار (`domain/model/Money.kt`) دون أي `Float`/`Double`.
- النظام التصميمي العربي RTL المدمج مع خطي **IBM Plex Sans Arabic** و **JetBrains Mono** وأيقونة تطبيق مخصصة.
- التنقل المتجاوب بين الهاتف (`NavigationBar`) والتابلت (`NavigationRail`) مع تبديل سريع بين دوري **المالك** و**الكاشير** وإعادة ضبط العرض.
- مخزن بيانات تجريبي مركزي (`DemoMarketsStore`) مهيّأ بالأرصدة الافتتاحية المطابقة للقسم (6) من وثيقة التأسيس.
- محرّك تشغيل وتحقق حي من سيناريو اليوم الكامل (القسم 6) داخل التطبيق وداخل اختبارات الوحدة.
- اختبارات وحدة آلية شاملة (`MarketsOsAccountingTest.kt`).

## تشغيل الاختبارات وبناء APK
```bash
# تشغيل اختبارات الوحدة المحاسبية (Pure JVM)
./gradlew :app:testDebugUnitTest

# بناء نسخة Debug APK
./gradlew :app:assembleDebug

# بناء نسخة Release APK (يتطلب مفاتيح توقيع المالك عبر متغيرات البيئة)
KEYSTORE_PATH=/path/to/upload-key.jks STORE_PASSWORD=... KEY_PASSWORD=... ./gradlew :app:assembleRelease
```

## توقيع التطبيق وملكية المستودع
- **لا تُرفع مفاتيح التوقيع (`*.jks`, `*.keystore`) الخاصة بالإنتاج إلى مستودع الكود.**
- يحتفظ مالك المشروع بنسخة مفتاح التوقيع (`upload-key.jks`) وكلمات مروره تحت سيطرته الكاملة، وتُحقن فقط وقت البناء عبر متغيرات البيئة `KEYSTORE_PATH` و`STORE_PASSWORD` و`KEY_PASSWORD`.
- يعتمد `app/build.gradle.kts` فعلياً على هذه المتغيرات داخل `signingConfigs.release`.
- جميع ملفات البناء (`build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `gradlew`) مضمّنة لإعادة إنتاج نفس الـ APK في أي وقت.

## الوثائق الهندسية
- `docs/ARCHITECTURE.md` — شرح الطبقات وخطة الاستبدال الإنتاجي المستقبلي.
- `docs/ADR-001-domain-and-money.md` — القرارات المعمارية وقواعد دقة الأموال والتقريب.
- `docs/REPORTS_SPEC.md` — مواصفات التقارير السبعة ومصادر التعمق (Drill-down).

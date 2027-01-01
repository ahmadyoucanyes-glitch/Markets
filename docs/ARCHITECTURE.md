# المعمارية البرمجية — Markets OS

## 1. فصل الطبقات
```
com.example/
├── domain/        # Pure Kotlin (صفر استيراد لمكتبات Android أو Compose)
│   ├── model/     # Money, Entities, StoreSnapshot, DomainResult/DomainError
│   ├── engine/    # AccountingRules, ReferenceScenario
│   └── repository/# عقود المستودعات ومحوّلات الطرفيات (Ports)
├── data/          # تنفيذات قابلة للاستبدال بالكامل
│   ├── demo/      # IraqiMarketSeed, DemoMarketsStore
│   └── adapters/  # SimulatedReceiptPrinter, SimulatedBarcodeScanner, SimulatedCashDrawer, SimulatedBackupService
├── di/            # AppContainer (Constructor Injection يدوي)
└── ui/            # Jetpack Compose + M3 + RTL + MVVM
    ├── theme/     # Color, Type, Theme (RTL forced)
    ├── components/# CommonComponents, Charts
    ├── navigation/# AppDestination, MarketsOsApp
    ├── state/     # MarketsViewModel (StateFlow<MarketsUiState>)
    └── screens/   # DashboardScreen, ArchitectureScreen, ModuleWorkspaceScreen
```

## 2. كيف يتم التحول إلى الإنتاج لاحقاً دون هدم الواجهات؟
1. **قاعدة البيانات الإنتاجية (SQLite + WAL + `synchronous=FULL`):**
   - يُنشأ تنفيذ جديد داخل `data/sqlite/` يطبّق نفس واجهات `domain/repository/*`.
   - يُغيَّر الربط داخل `di/AppContainer.kt` فقط. لا تتغير أي شاشة في `ui/` ولا معادلة في `domain/`.
2. **الأجهزة الطرفية الحقيقية:**
   - استبدال `SimulatedReceiptPrinter` بـ `EscPosReceiptPrinter` (تصيير Bitmap RTL + أوامر `GS v 0`).
   - استبدال `SimulatedBarcodeScanner` بـ HID listener.
   - استبدال `SimulatedCashDrawer` بنبضة `ESC p` خلف الطابعة.
   - استبدال `SimulatedBackupService` بنسخ SQLite Online Backup مشفّر مع `SHA-256`.
3. **التوسع المستقبلي لـ Windows (Kotlin Multiplatform / Compose Multiplatform):**
   - بما أن `domain/` خالٍ تماماً من `android.*`، ينتقل مباشرةً إلى `commonMain` دون إعادة كتابة المنطق المحاسبي أو الاختبارات.
   - جميع المعرّفات بصيغة UUID (`String`) وكل العمليات تحمل `idempotencyKey` وطابعاً زمنياً (`epochMs`) لتسهيل المزامنة أو التعدد لاحقاً.

## 3. خارطة المراحل المعتمدة
- **المرحلة 1 (الحالية):** الأساس المعماري، العقود، التصميم العربي RTL، التنقل، المخزن المركزي، سيناريو القسم 6، اختبارات الوحدة، والتوثيق.
- **المرحلة 2:** الشاشات التفاعلية الكاملة للوحة التحكم، نقطة البيع POS (الدفع المختلط والإيصال الرقمي)، المنتجات والمخزون، والمشتريات والموردين.
- **المرحلة 3:** الشاشات التفاعلية للعملاء والديون والتحصيلات، المرتجعات المبسطة، الصناديق والعملات والمصروفات، الورديات والإغلاق، والتقارير السبعة مع التعمق (Drill-down).
- **المرحلة 4:** الصقل النهائي، الفحص على هاتف وتابلت، دليل العرض التسويقي، والتسليم النهائي.

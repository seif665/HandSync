# HandSync — يد روبوتية تُدار بحركة اليد

**English summary:** HandSync is a robotic hand that mirrors the movement of a human hand captured by a phone camera. The Android app tracks 21 hand landmarks on the device, converts them into five finger angles, and streams them over Bluetooth LE to an ESP32 that drives five servos through a PCA9685 board. The app is organised as six sections: live hand control, gesture recognition, Arabic finger spelling, team recognition, learning mode, and history with statistics. There is also a browser version of the same six sections. Everything runs on the phone; no image is uploaded. The team tested it on the physical build and the hand drives the servos.

---

## نظرة عامة

المشروع: يد روبوتية تحاكي حركة يد المستخدم من كاميرا الموبايل، بدون لابتوب أثناء التشغيل.
كل المعالجة تحدث على الموبايل نفسه، ولا تُرفع أي صورة ولا أي بيانات.

- نسخة الويب المنشورة: <https://seif665.github.io/HandSync/>
- النسخة الأصلية قبل إعادة البناء: <https://github.com/seif665/HandSync-original>

## المعمارية

```
كاميرا الموبايل (CameraX)
        │  إطارات الفيديو
        ▼
MediaPipe على الجهاز
(Hand Landmarker / Gesture Recognizer)
        │  ٢١ نقطة لليد  →  زاوية انثناء لكل إصبع (٠–١٨٠)
        ▼
طبقة التحكم في التطبيق
(تسليح يدوي + إرسال بمعدل ٢٠ مرة/ثانية + أمر STOP عند فقدان اليد)
        │  Bluetooth LE: خدمة FFE0 / خاصية FFE1
        ▼
ESP32  (firmware/handsync_esp32.ino)
        │  I2C
        ▼
PCA9685  →  ٥ سيرفوهات: إبهام، سبابة، وسطى، بنصر، خنصر
```

النسخة الأصلية كانت تعتمد على اللابتوب والكاميرا الخارجية؛ النسخة الحالية تعمل على الموبايل وحده.

## الأقسام الستة

| القسم | ما يفعله | الحالة |
|---|---|---|
| التحكم المباشر باليد | يقرأ اليد ويرسل الخمس زوايا إلى ESP32، مع تسليح يدوي وSTOP عند فقدان اليد | يعمل، ومُختبَر على البناء الفيزيائي: حركة اليد تحرّك السيرفوهات |
| التعرف على الإيماءات | كف مفتوح، قبضة، علامة النصر، إبهام لأعلى، مع نسبة الثقة | يعمل |
| مساعد لغة الإشارة | تجميع حروف متهجّاة بالأصابع في كلمة ونطقها بالصوت | يعمل، وخريطة الحروف اصطلاح المشروع (انظر أدناه) |
| التعرف على الفريق | لكل عضو نمط أصابع، ويظهر اسمه ورقمه وصورته | يعمل، والبيانات ناقصة: ١٨ اسماً بلا أرقام ولا صور |
| وضع التعلم | يعرض إيماءة مطلوبة ويحكم على محاولة المستخدم ويحفظ النتيجة | يعمل |
| السجل والإحصائيات | كل إيماءة مُعرَّفة تُحفظ على الموبايل مع العدّادات | يعمل |

## بنية المجلدات

```
.
├── android-native/          تطبيق أندرويد (Kotlin)
│   ├── app/src/main/java/com/handsync/nativeapp/
│   │   ├── MainMenuActivity.kt      الشاشة الرئيسية بالأقسام الستة
│   │   ├── MainActivity.kt          التحكم المباشر باليد + BLE
│   │   ├── GestureActivity.kt       التعرف على الإيماءات
│   │   ├── SignActivity.kt          مساعد لغة الإشارة
│   │   ├── TeamActivity.kt          التعرف على الفريق
│   │   ├── LearningActivity.kt      وضع التعلم
│   │   ├── HistoryActivity.kt       السجل والإحصائيات
│   │   ├── Esp32BleClient.kt        اتصال ESP32
│   │   ├── HandAngles.kt            حساب انثناء الأصابع
│   │   ├── FingerPattern.kt         نمط الأصابع وتثبيته
│   │   ├── TeamRoster.kt            قراءة قائمة الفريق
│   │   ├── SignAlphabet.kt          الحروف وبناء الكلمة
│   │   ├── HistoryStore.kt          حفظ السجل
│   │   └── GestureLabels.kt         أسماء الإيماءات
│   ├── app/src/main/assets/         الموديلات + team.json + signs.json
│   └── app/src/test/                اختبارات الوحدة
├── src/                     نسخة الويب (React + Vite)
├── public/mediapipe/        ملفات wasm والموديلات، محلية للنسخة الاحتياطية
├── firmware/                برنامج ESP32 + دليل التوصيل بالعربية
├── docs/                    نسخة الويب المبنية والمنشورة على GitHub Pages
├── prepare-assets.sh        ينسخ ملفات MediaPipe إلى public/
└── CHANGES-android.md, CHANGES-web.md   سجل التغييرات
```

## بناء تطبيق أندرويد

المتطلبات: Android Studio (أو سطر أوامر) + Android SDK 35 + JDK 17.

```bash
cd android-native
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew assembleDebug          # الملف الناتج: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # اختبارات الوحدة
```

النسخة الحالية مبنية لمعالج arm64 فقط لتقليل حجم الملف. لإصدار يشتغل على أجهزة أقدم، احذف سطر `abiFilters` من `app/build.gradle.kts`.

## تشغيل نسخة الويب

```bash
npm install
./prepare-assets.sh     # ينسخ wasm وينزّل الموديلين إلى public/mediapipe
npm run build           # الناتج في dist/
npm run dev             # للتطوير على المنفذ 3000
```

نسخة الويب تحتاج كاميرا و HTTPS (أو localhost). متصفح Chrome على أندرويد يدعم أيضاً Web Bluetooth، وهو ما يحتاجه قسم التحكم باليد من المتصفح.

## العتاد والتوصيل

| القطعة | العدد |
|---|---|
| ESP32 DevKit | ١ |
| PCA9685 (١٦ قناة، I2C) | ١ |
| سيرفو MG996R أو MG995 | ٥ |
| مزوّد ٥–٦ فولت بتيار كافٍ للسيرفوهات (مثلاً LM2596 من ١٢ فولت) | ١ |
| أرضي مشترك بين المزوّد وPCA9685 وESP32 | — |

التوصيل: `GPIO21 → SDA`، `GPIO22 → SCL`، `3V3 → VCC`، `GND → GND`، والسيرفوهات على القنوات ٠ إلى ٤ بالترتيب: إبهام، سبابة، وسطى، بنصر، خنصر.
التفاصيل الكاملة والمعايرة الآمنة في `firmware/README.md`، ولا تُشغّل السيرفوهات وهي موصولة بالميكانيكا قبل معايرة الحدود.

## ما تم اختباره

اختبار الفريق على البناء الفيزيائي:
- النظام جُرِّب على اليد الروبوتية الفعلية، وحركة اليد تُحرِّك السيرفوهات. هذا اختبار الفريق على العتاد، وليس قياساً أجريناه نحن.

ما تحققنا منه نحن:
- تطبيق أندرويد: البناء ناجح (`assembleDebug`)، و٢٢ اختبار وحدة تمر (أسماء الإيماءات، نمط الأصابع، سجل الإحصاءات، الحروف وبناء الكلمة).
- نسخة الويب: البناء ناجح، وجُرّبت في Chrome، والموديل وwasm يُخدمان من الموقع نفسه بدون CDN، والنسخة منشورة وتعمل.

## ملاحظات صريحة

- خريطة الحروف العربية في `android-native/app/src/main/assets/signs.json` هي اصطلاح هذا المشروع: لكل حرف نمط أصابع واحد. وهي ليست جدول لغة الإشارة العربية الرسمي، ويجب استبدالها بالجدول الرسمي إن توفّر.
- نطق الكلمة يعتمد على وجود صوت عربي مثبّت على الموبايل؛ وبدونه تظهر الكلمة على الشاشة ويُنبّه التطبيق.
- قائمة الفريق في `team.json` فيها ١٨ اسماً حقيقياً بلا أرقام ولا صور، وأربعة أماكن مؤقتة.
- الموديلات المستخدمة من MediaPipe برخصة Apache-2.0، ومصادرها مذكورة في `android-native/README.md`.

## فريق العمل — Team

@seif665  
@ahmedzaky74  
@cvzvt9whfc-png  
@ahmedhi853-dev  
@Ahmedelboghdadyy  
@Haneen-saad  
@raghadyousry137  
@Medo_Elsayed  
@mai-3ssam7  
@shadwaesam112-ctrl  
@me8553972_cmyk  
@HaneenRamadan01

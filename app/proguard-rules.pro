# Falke Code: правила R8 для release-сборки.
# Цель — сохранить модели JSON, сетевой слой, Git (JGit), Room, Compose,
# ML Kit и криптографию Jetpack Security, чтобы ничего не падало в рантайме.

-keepattributes *Annotation*,InnerClasses,Signature,Exceptions,SourceFile,LineNumberTable
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault

# ---- Модели приложения и JSON-сериализация ----
-keep class com.example.subq_code.data.** { *; }
-keep class com.example.subq_code.network.** { *; }
# Нативный генератор Office-документов (.docx/.xlsx/.pptx) должен пережить R8.
-keep class com.example.subq_code.tools.OfficeDocumentWriter { *; }
-keepclassmembers class com.example.subq_code.** {
    <fields>;
    <init>(...);
}
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    *;
}
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# ---- Kotlin / coroutines / reflection ----
-keep class kotlin.Metadata { *; }
-keep class kotlin.reflect.** { *; }
-dontwarn kotlin.reflect.**
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# ---- Compose ----
-dontwarn androidx.compose.**
-keep class androidx.compose.runtime.** { *; }
-keepclassmembers class androidx.compose.runtime.** { *; }

# ---- Room ----
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.**

# ---- OkHttp / Okio ----
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# ---- JGit ----
-keep class org.eclipse.jgit.** { *; }
-keep class org.eclipse.jgit.transport.** { *; }
-dontwarn org.eclipse.jgit.**
-dontwarn org.slf4j.**

# ---- Jetpack Security / Tink ----
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**
-keep class androidx.security.crypto.** { *; }

# ---- ML Kit (OCR) ----
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# ---- Tesseract (OCR, JNI) ----
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }
-dontwarn com.googlecode.**

# ---- Прочее ----
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.ksp) apply false
}

// Cihaz testleri tek tablette koşuyor. Gradle paralel açıkken `:app` ve `:backup` cihaz testleri
// aynı ADB oturumunu ve uygulama veritabanını paylaşmaya çalışıp WAL kilidi / kapalı ADB
// hatasıyla düşebiliyor. Cihaz testi görevlerini proje yoluna göre sıraya koyarız; normal
// derleme ve birim testleri paralel kalır.
gradle.projectsEvaluated {
    subprojects
        .mapNotNull { project ->
            project.tasks.findByName("connectedDebugAndroidTest")
                ?.let { task -> project.path to task }
        }
        .sortedBy { (path, _) -> path }
        .zipWithNext()
        .forEach { (previous, next) -> next.second.mustRunAfter(previous.second) }
}

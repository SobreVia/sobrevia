plugins { id("com.android.application") }
android {
    namespace = "io.github.sobrevia"
    compileSdk = 37
    defaultConfig {
        applicationId = "io.github.sobrevia"
        minSdk = 33
        targetSdk = 37
        versionCode = 23
        versionName = "0.23"
    }
}
// Os radares ficam em dados/, na raiz do projeto.
android.sourceSets.getByName("main").assets.directories.add(rootProject.file("../dados").path)

dependencies { testImplementation("junit:junit:4.13.2") }

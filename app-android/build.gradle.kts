plugins { id("com.android.application") version "9.5.3" apply false }

// O projeto fica em um NAS; compilar no disco local e bem mais rapido.
val saida = providers.gradleProperty("saidaLocal").orNull
if (saida != null) allprojects { layout.buildDirectory.set(file("$saida/${project.name}")) }

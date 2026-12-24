plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(androidx.gradle)
    implementation(kotlinx.gradle)
    implementation(kotlinx.compose.compiler.gradle)
    implementation(libs.spotless.gradle)
    implementation(gradleApi())

    implementation(files(libs.javaClass.superclass.protectionDomain.codeSource.location))
    implementation(files(androidx.javaClass.superclass.protectionDomain.codeSource.location))
    implementation(files(compose.javaClass.superclass.protectionDomain.codeSource.location))
    implementation(files(kotlinx.javaClass.superclass.protectionDomain.codeSource.location))
}

repositories {
    gradlePluginPortal()
    google()
    maven(url = "https://maven-central.storage-download.googleapis.com/maven2/") { name = "MavenCentralMirror" }
    mavenCentral()
    exclusiveContent {
        forRepository {
            maven(url = "https://www.jitpack.io")
        }
        filter {
            includeGroup("com.github.aniyomiorg")
            includeGroup("com.github.Blatzar")
            includeGroup("com.github.chrisbanes")
            includeGroup("com.github.gpanther")
            includeGroup("com.github.jmir1")
            includeGroup("com.github.mihon")
            includeGroup("com.github.mihonapp")
            includeGroup("com.github.recloudstream.cloudstream")
            includeGroup("com.github.requery")
            includeGroup("com.github.tachiyomiorg")
            includeGroup("com.github.TeamNewPipe")
            includeGroup("com.github.teamnewpipe")
            includeGroup("com.github.zhanghai.quickjs-java")
        }
    }
}

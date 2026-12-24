pluginManagement {
    resolutionStrategy {
        eachPlugin {
            val regex = "com.android.(library|application)".toRegex()
            if (regex matches requested.id.id) {
                useModule("com.android.tools.build:gradle:${requested.version}")
            }
        }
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
}

dependencyResolutionManagement {
    versionCatalogs {
        create("kotlinx") {
            from(files("gradle/kotlinx.versions.toml"))
        }
        create("androidx") {
            from(files("gradle/androidx.versions.toml"))
        }
        create("compose") {
            from(files("gradle/compose.versions.toml"))
        }
        create("aniyomilibs") {
            from(files("gradle/aniyomi.versions.toml"))
        }
    }
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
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
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "Rayniyomi"
include(":app")
include(":core-metadata")
include(":core:archive")
include(":core:common")
include(":data")
include(":domain")
include(":i18n")
include(":i18n-aniyomi")
include(":presentation-core")
include(":presentation-widget")
include(":source-api")
include(":source-local")

include(":lightnovel-contract")
include(":lightnovel-plugin")

include(":cloudstream-runtime")
include(":cloudstream-runtime-contract")
include(":cloudstream-runtime-host")

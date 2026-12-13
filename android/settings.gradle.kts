// 運動地圖 Android 專案設定 / Project settings for the 運動地圖 Android app
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
// 找不到需要的 JDK 版本時自動下載（單元測試用 JDK 21 跑，見 app/build.gradle.kts）
// Downloads a missing JDK automatically (unit tests run on JDK 21, see app/build.gradle.kts)
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "SportMap"
include(":app")

pluginManagement {
    repositories {
        maven { setUrl("https://mirrors.cloud.tencent.com/maven") }
        maven { setUrl("https://mirrors.cloud.tencent.com/gradle-plugin-portal") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { setUrl("https://mirrors.cloud.tencent.com/maven") }
        google()
        mavenCentral()
    }
}

rootProject.name = "BroadbandTool"
include(":app")

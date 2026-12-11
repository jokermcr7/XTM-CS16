import com.android.build.api.dsl.LibraryExtension

// :cs16 = CS16Client native libraries (client, menu, ReGameDLL server, YaPB bots), merged into the app APK
plugins {
    id("com.android.library")
}

val abis = (providers.gradleProperty("xtm.abis").orNull ?: "arm64-v8a,armeabi-v7a").split(",")

extensions.configure<LibraryExtension> {
    namespace = "io.xtm.cs16.client"
    ndkVersion = "28.2.13676358"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
        ndk { abiFilters.addAll(abis) }
    }

    externalNativeBuild {
        cmake {
            version = "3.22.1"
            path = rootDir.parentFile.resolve("client/cs16-client/CMakeLists.txt")
        }
    }
}

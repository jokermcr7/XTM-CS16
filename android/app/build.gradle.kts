import com.android.build.api.dsl.ApplicationExtension

// :app = XTM UI + SDL java + Xash3D FWGS native engine (waf via AGP's ninja support, as upstream does)
plugins {
    id("com.android.application")
}

val engineRoot = rootDir.parentFile.resolve("engine/xash3d-fwgs")
val abis = (providers.gradleProperty("xtm.abis").orNull ?: "arm64-v8a,armeabi-v7a").split(",").toSet()
val keystore: String? = System.getenv("KEYSTORE_FILE_PATH")
val generatedJniLibs = layout.buildDirectory.dir("generated/xtmJniLibs")

extensions.configure<ApplicationExtension> {
    namespace = "io.xtm.cs16"
    ndkVersion = "29.0.14206865"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.xtm.cs16"
        minSdk = 24
        targetSdk = 35
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "0.1.0"
        ndk { abiFilters.addAll(abis) }

        externalNativeBuild {
            experimentalProperties["ninja.abiFilters"] = abis
            experimentalProperties["ninja.path"] = File(engineRoot, "wscript").path
            experimentalProperties["ninja.configure"] = "run-python"
            experimentalProperties["ninja.arguments"] = setOf(
                File(engineRoot, "scripts/configure-ninja.py").path,
                engineRoot.path,
                "--variant=\${ndk.variantName}",
                "--abi=\${ndk.abi}",
                "--configuration-dir=\${ndk.buildRoot}",
                "--ndk-version=\${ndk.moduleNdkVersion}",
                "--min-sdk-version=\${ndk.minPlatform}",
                "--ndk-root=${androidComponents.sdkComponents.ndkDirectory.get()}",
                "--xtm-jni-libs-dir=${generatedJniLibs.get().asFile.path}",
                "-p:Configuration=\${ndk.variantName}",
                "-p:Platform=\${ndk.abi}"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    sourceSets {
        getByName("main") {
            assets.directories.add(File(engineRoot, "3rdparty/extras/xash-extras").path)
            java.directories.add(File(engineRoot, "3rdparty/SDL/android-project/app/src/main/java").path)
            jniLibs.srcDir(generatedJniLibs.get().asFile)
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true // the engine dlopen()s game libraries from nativeLibraryDir
        }
    }

    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false // SDL and the engine call Java methods by name
            if (keystore != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(project(":cs16"))
}

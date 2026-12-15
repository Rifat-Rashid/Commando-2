plugins {
    alias(libs.plugins.android.application)
}

val gdxVersion = "1.14.2"
val abi = providers.gradleProperty("abi").orElse("arm64-v8a").get()
require(abi in setOf("arm64-v8a", "x86_64"))
val natives = configurations.create("natives")
val extractNatives = tasks.register<Sync>("extractNatives") {
    from(zipTree(natives.singleFile)) {
        include("libgdx.so")
        into(abi)
    }
    into(layout.buildDirectory.dir("generated/gdx"))
}

android {
    namespace = "com.genius.commando2"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = "com.genius.commando2"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters += abi }
    }
    sourceSets.named("main") {
        jniLibs.srcDir(layout.buildDirectory.dir("generated/gdx").get().asFile)
    }
    androidResources { noCompress += "mp3" }
    // The game supplies its own glyphs and uses only the 2D renderer.
    packaging.resources.excludes += setOf(
        "com/badlogic/gdx/utils/lsans-15.fnt",
        "com/badlogic/gdx/utils/lsans-15.png",
        "com/badlogic/gdx/graphics/g3d/**/*.glsl",
        "com/badlogic/gdx/utils/*.rl",
        "com/badlogic/gdx.gwt.xml"
    )
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

tasks.named("preBuild") { dependsOn(extractNatives) }

dependencies {
    implementation("com.badlogicgames.gdx:gdx:$gdxVersion")
    implementation("com.badlogicgames.gdx:gdx-backend-android:$gdxVersion")
    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-$abi")
}

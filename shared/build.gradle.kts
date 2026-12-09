import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
  id("org.jetbrains.kotlin.multiplatform")
}

val isMacOs = System.getProperty("os.name").lowercase().contains("mac")
val enableIosTargets =
  isMacOs || providers.gradleProperty("safeher.enableIosTargets").orNull?.toBoolean() == true

kotlin {
  jvm {
    compilerOptions {
      jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
  }

  if (enableIosTargets) {
    listOf(
      iosX64(),
      iosArm64(),
      iosSimulatorArm64()
    ).forEach { iosTarget ->
      iosTarget.binaries.framework {
        baseName = "SafeHerShared"
        isStatic = true
      }
    }
  }

  sourceSets {
    val commonMain by getting {
      dependencies {
        implementation(libs.kotlinx.coroutines.core)
      }
    }
    val commonTest by getting {
      dependencies {
        implementation(kotlin("test"))
      }
    }
    val jvmMain by getting
    val jvmTest by getting {
      dependencies {
        implementation(libs.junit)
      }
    }
  }
}

plugins {
    kotlin("jvm")
}

kotlin {
    jvmToolchain(17)
    sourceSets {
        main {
            kotlin.srcDir(rootProject.file("app/src/domain/kotlin"))
        }
        test {
            kotlin.srcDir(rootProject.file("app/src/domainTest/kotlin"))
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

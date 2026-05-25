plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktor)
    alias(libs.plugins.sqldelight)
    application
}

application {
    mainClass.set("uk.kulikov.macroslite.server.ApplicationKt")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=${System.getProperty("io.ktor.development", "false")}")
}

dependencies {
    implementation(project(":shared:api"))
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.serialization.json)
    implementation(libs.sqldelight.sqlite.driver)
    implementation(libs.bcrypt)
    implementation(libs.logback.classic)

    testImplementation(libs.ktor.server.test)
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testImplementation(kotlin("test"))
    testImplementation(libs.ktor.client.content.negotiation)
    testImplementation(libs.ktor.client.auth)
    testImplementation(libs.ktor.serialization.json)
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.test { useJUnitPlatform() }

sqldelight {
    databases {
        create("ServerDatabase") {
            packageName.set("uk.kulikov.macroslite.server.db")
        }
    }
}

ktor { fatJar { archiveFileName.set("macros-server.jar") } }

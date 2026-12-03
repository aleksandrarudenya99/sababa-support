plugins {
    kotlin("jvm") version "2.2.20"
    kotlin("plugin.serialization") version "2.2.20"
    application
}

group = "dev.sababa"
version = "0.1.0"

repositories {
    mavenCentral()
}

val mcpSdkVersion = "0.7.0"
val ktorVersion = "3.2.3"

dependencies {
    implementation("io.modelcontextprotocol:kotlin-sdk:$mcpSdkVersion")
    implementation("io.ktor:ktor-server-cio:$ktorVersion")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("ch.qos.logback:logback-classic:1.5.18")

    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass.set("dev.sababa.core.ApplicationKt")
}

tasks.test {
    useJUnitPlatform()
}

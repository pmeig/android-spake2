plugins {
    java
}

sourceSets.named("main") {
    java.srcDir("../library/src/main/java")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    // The host build of the native library (`cargo build --release` in rust/).
    val natives = providers.gradleProperty("nativeDir").getOrElse("../rust/target/release")
    systemProperty("java.library.path", file(natives).absolutePath)
}

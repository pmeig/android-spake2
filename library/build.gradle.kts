plugins {
    alias(libs.plugins.android.library)
    `maven-publish`
    signing
}

/** Built by `scripts/build-native.sh`: one folder per ABI. */
val nativeLibs = layout.buildDirectory.dir("rustJniLibs")
val abis = listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")

android {
    namespace = "io.github.pmeig.spake2"
    compileSdk = 36

    defaultConfig {
        minSdk = 21
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets.getByName("main") {
        jniLibs.directories.add(nativeLibs.get().asFile.path)
        // Apache-2.0 and the licences of the Rust crates inside the native library.
        resources.directories.add("src/main/notices")
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

val checkNativeLibs = tasks.register("checkNativeLibs") {
    val folder = nativeLibs
    val expected = abis
    doLast {
        val missing = expected.filterNot { folder.get().file("$it/libandroid_spake2.so").asFile.isFile }
        require(missing.isEmpty()) { "Missing native library for $missing: run scripts/build-native.sh" }
    }
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(checkNativeLibs) }

// The Java sources use no Android type: the JDK documents them (AGP's Dokka step fails on them).
val javadocSources = tasks.register<Javadoc>("javadocSources") {
    source = fileTree("src/main/java")
    classpath = files()
    setDestinationDir(layout.buildDirectory.dir("docs/javadoc").get().asFile)
}
val javadocJar = tasks.register<Jar>("javadocJar") {
    archiveClassifier = "javadoc"
    from(javadocSources)
}

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = project.group.toString()
            artifactId = "android-spake2"
            version = project.version.toString()
            afterEvaluate { from(components["release"]) }
            artifact(javadocJar)
            pom {
                name = "android-spake2"
                description = "SPAKE2 password-authenticated key exchange for Android, over the RustCrypto spake2 crate"
                url = "https://github.com/pmeig/android-spake2"
                licenses {
                    license {
                        name = "Apache-2.0"
                        url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                    }
                }
                developers {
                    developer {
                        id = "pmeig"
                        name = "pmeig"
                        url = "https://github.com/pmeig"
                    }
                }
                scm {
                    connection = "scm:git:https://github.com/pmeig/android-spake2.git"
                    developerConnection = "scm:git:ssh://git@github.com/pmeig/android-spake2.git"
                    url = "https://github.com/pmeig/android-spake2"
                }
            }
        }
    }
    repositories {
        // A local folder: scripts/central-upload.sh zips it and sends it to the Central Portal.
        maven {
            name = "centralStaging"
            url = uri(layout.buildDirectory.dir("central-staging"))
        }
    }
}

// Signed only when the key is given (release workflow): a local or CI build stays unsigned.
val signingKey: String? = providers.environmentVariable("SIGNING_KEY").orNull
signing {
    isRequired = !signingKey.isNullOrBlank()
    if (!signingKey.isNullOrBlank()) {
        useInMemoryPgpKeys(signingKey, providers.environmentVariable("SIGNING_PASSPHRASE").orNull)
        sign(publishing.publications)
    }
}

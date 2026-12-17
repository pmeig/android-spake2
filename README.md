# android-spake2

SPAKE2 password-authenticated key exchange for Android (and the JVM API shape of it), over the
[RustCrypto `spake2`](https://crates.io/crates/spake2) crate, version 0.5.0-pre.0 (a pre-release), Ed25519 group.

**Security notice: the `spake2` crate has had no independent security audit**, and neither has this
binding. Decide whether that is acceptable for your use.

## Use

```kotlin
repositories { mavenCentral() }
dependencies { implementation("io.github.pmeig:android-spake2:0.1.0") }
```

```java
// One side is the client, the other the server; both pass the identities in the same order.
try (Spake2 exchange = Spake2.client(password, clientId, serverId)) {   // or Spake2.server(...)
    send(exchange.message());
    byte[] key = exchange.finish(receive());   // 32 bytes
}
```

- A wrong password is **not** an error: the two keys differ. Confirm the key before trusting it (for
  example use it as the pre-shared key of an authenticated handshake such as Noise).
- One instance, one exchange. Limit how many wrong guesses you accept: each attempt tests one password.
- The library wipes the key copies it makes; the `spake2` crate does not promise to wipe its state, and
  the returned Java array is yours to clear.
- Wire compatible with a Rust peer using `spake2 = "=0.5.0-pre.0"`: the client is `start_a`, the server `start_b`.

Android 5.0 (API 21) or later; ABIs `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`.

## Build

Needs Rust (with the four Android targets), an Android NDK (r28+), JDK 17+ and the Android SDK.

```sh
cargo test --manifest-path rust/Cargo.toml                 # native logic
cargo build --release --manifest-path rust/Cargo.toml      # host library for the next line
./gradlew -p jvm-test test                                 # Java API through JNI, no Android needed
ANDROID_NDK_HOME=... bash scripts/build-native.sh          # the four .so files
./gradlew :library:assembleRelease                         # the AAR
```

After a dependency change run `bash scripts/third-party-notices.sh`.

## Release (Maven Central)

The namespace `io.github.pmeig`, the Central Portal token and the signing key are those of the other
pmeig libraries, read from Vault: `pmeig/cicd/data/artifactory/sonatype` (`user`, `password`) and
`pmeig/cicd/data/artifactory/sonatype/gpg` (`secret`: the private key in base64, `key`: its id,
`passphrase`). Once per repository: set the secrets `VAULT_ROLE_ID` and `VAULT_SECRET_ID` and give it a
self-hosted runner with the labels `pmeig` and `mvn`.

Each release: run the `release` workflow with the version, then publish the deployment by hand on the
portal. A published version can never be changed or removed.

## Licence

[Apache-2.0](LICENSE). The licences of the crates inside the native library ship in the AAR
(`META-INF/android-spake2/`).

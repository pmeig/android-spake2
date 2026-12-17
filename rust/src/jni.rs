//! JNI entry points of `io.github.pmeig.spake2.Spake2`. Conversions only: the logic is in [`crate`].
//! A failure returns `null`, which the Java side turns into an exception.

use jni::JNIEnv;
use jni::objects::{JByteArray, JClass};
use jni::sys::{JNI_FALSE, jboolean, jbyteArray, jlong};
use zeroize::Zeroizing;

fn array(env: &JNIEnv<'_>, bytes: Option<&[u8]>) -> jbyteArray {
    bytes
        .and_then(|bytes| env.byte_array_from_slice(bytes).ok())
        .map_or(std::ptr::null_mut(), JByteArray::into_raw)
}

fn bytes(env: &JNIEnv<'_>, array: &JByteArray<'_>) -> Option<Zeroizing<Vec<u8>>> {
    env.convert_byte_array(array).ok().map(Zeroizing::new)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_io_github_pmeig_spake2_Spake2_nativeStart<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    server: jboolean,
    password: JByteArray<'local>,
    client_id: JByteArray<'local>,
    server_id: JByteArray<'local>,
) -> jbyteArray {
    let started = bytes(&env, &password)
        .zip(bytes(&env, &client_id))
        .zip(bytes(&env, &server_id))
        .map(|((password, client_id), server_id)| {
            crate::start(server != JNI_FALSE, &password, &client_id, &server_id)
        });
    array(&env, started.as_deref())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_io_github_pmeig_spake2_Spake2_nativeFinish<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    handle: jlong,
    peer_message: JByteArray<'local>,
) -> jbyteArray {
    let key = bytes(&env, &peer_message).and_then(|message| crate::finish(handle, &message));
    array(&env, key.as_deref().map(Vec::as_slice))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_io_github_pmeig_spake2_Spake2_nativeCancel<'local>(
    _env: JNIEnv<'local>,
    _class: JClass<'local>,
    handle: jlong,
) {
    crate::cancel(handle);
}

//! SPAKE2 (Ed25519 group) of the RustCrypto `spake2` crate, for callers that cannot hold a Rust value:
//! a started exchange stays here, known by a handle, until it is finished or cancelled.

pub mod jni;

use std::collections::HashMap;
use std::sync::{LazyLock, Mutex, MutexGuard, PoisonError};

use spake2::{Ed25519Group, Identity, Password, Spake2};
use zeroize::Zeroizing;

type Exchange = Spake2<Ed25519Group>;

/// The last handle given and the exchanges waiting for the message of the peer.
static RUNNING: LazyLock<Mutex<(i64, HashMap<i64, Exchange>)>> = LazyLock::new(Mutex::default);

fn running() -> MutexGuard<'static, (i64, HashMap<i64, Exchange>)> {
    RUNNING.lock().unwrap_or_else(PoisonError::into_inner)
}

/// Starts one side. Returns the handle (8 bytes, big endian) followed by the message for the peer.
#[must_use]
pub fn start(server: bool, password: &[u8], client_id: &[u8], server_id: &[u8]) -> Vec<u8> {
    let password = Password::new(password);
    let (client_id, server_id) = (Identity::new(client_id), Identity::new(server_id));
    let (exchange, message) = if server {
        Exchange::start_b(&password, &client_id, &server_id)
    } else {
        Exchange::start_a(&password, &client_id, &server_id)
    };
    let mut running = running();
    running.0 += 1;
    let handle = running.0;
    running.1.insert(handle, exchange);
    [handle.to_be_bytes().as_slice(), &message].concat()
}

fn take(handle: i64) -> Option<Exchange> {
    running().1.remove(&handle)
}

/// Ends the exchange of `handle` with the message of the peer: the shared key. `None` when the handle
/// is unknown or already used, or the message is not one of the other side.
#[must_use]
pub fn finish(handle: i64, peer_message: &[u8]) -> Option<Zeroizing<Vec<u8>>> {
    take(handle)?.finish(peer_message).ok().map(Zeroizing::new)
}

/// Forgets an exchange that will not be finished.
pub fn cancel(handle: i64) {
    drop(take(handle));
}

#[cfg(test)]
mod tests {
    use super::*;

    fn split(started: &[u8]) -> (i64, &[u8]) {
        let (handle, message) = started.split_at(8);
        (i64::from_be_bytes(handle.try_into().unwrap()), message)
    }

    fn keys(client: &[u8], server: &[u8]) -> (Vec<u8>, Vec<u8>) {
        let a = start(false, client, b"a", b"b");
        let b = start(true, server, b"a", b"b");
        let ((a, from_a), (b, from_b)) = (split(&a), split(&b));
        (
            finish(a, from_b).unwrap().to_vec(),
            finish(b, from_a).unwrap().to_vec(),
        )
    }

    #[test]
    fn should_agree_for_the_same_password_only() {
        let (client, server) = keys(b"secret", b"secret");
        assert_eq!(client, server);
        assert_eq!(client.len(), 32);
        assert_ne!(keys(b"secret", b"secret").0, client);

        let (client, server) = keys(b"secreT", b"secret");
        assert_ne!(client, server);
    }

    #[test]
    fn should_finish_once_and_refuse_a_wrong_message() {
        let started = start(false, b"p", b"a", b"b");
        let (handle, own) = split(&started);
        assert!(finish(handle, own).is_none());
        assert!(finish(handle, own).is_none());

        let started = start(true, b"p", b"a", b"b");
        assert!(finish(split(&started).0, b"short").is_none());
    }

    #[test]
    fn should_forget_a_cancelled_exchange() {
        let a = start(false, b"p", b"a", b"b");
        let b = start(true, b"p", b"a", b"b");

        cancel(split(&a).0);

        assert!(finish(split(&a).0, split(&b).1).is_none());
    }
}

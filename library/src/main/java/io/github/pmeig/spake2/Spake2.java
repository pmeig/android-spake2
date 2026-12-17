package io.github.pmeig.spake2;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Objects;

/**
 * One side of a SPAKE2 password-authenticated key exchange (Ed25519 group), backed by the RustCrypto
 * {@code spake2} crate. <strong>That crate has had no independent security audit.</strong>
 *
 * <p>Each side creates an instance, sends {@link #message()} to the other and calls
 * {@link #finish(byte[])} with what it receives. Both get the same 32-byte key only if they used the
 * same password and identities. A wrong password raises no error here: it gives a different key, so
 * the key <strong>must</strong> be confirmed (for example as the pre-shared key of an authenticated
 * handshake) before it is trusted.
 *
 * <p>An instance is used once. Close it if it is not finished.
 */
public final class Spake2 implements AutoCloseable {
    static {
        System.loadLibrary("android_spake2");
    }

    private final long handle;
    private final byte[] message;
    private boolean done;

    private Spake2(boolean server, byte[] password, byte[] clientIdentity, byte[] serverIdentity) {
        byte[] started = nativeStart(
                server,
                Objects.requireNonNull(password, "password"),
                Objects.requireNonNull(clientIdentity, "clientIdentity"),
                Objects.requireNonNull(serverIdentity, "serverIdentity"));
        if (started == null) {
            throw new IllegalStateException("SPAKE2 could not start");
        }
        handle = ByteBuffer.wrap(started).getLong();
        message = Arrays.copyOfRange(started, Long.BYTES, started.length);
    }

    /** The side called A in SPAKE2. The password array is not kept: the caller may wipe it. */
    public static Spake2 client(byte[] password, byte[] clientIdentity, byte[] serverIdentity) {
        return new Spake2(false, password, clientIdentity, serverIdentity);
    }

    /** The side called B in SPAKE2, with the same identities in the same order as the client. */
    public static Spake2 server(byte[] password, byte[] clientIdentity, byte[] serverIdentity) {
        return new Spake2(true, password, clientIdentity, serverIdentity);
    }

    /** The message to send to the other side. */
    public byte[] message() {
        return message.clone();
    }

    /**
     * The shared key, from the message of the other side.
     *
     * @throws IllegalStateException if this instance was already finished or closed
     * @throws IllegalArgumentException if the message is not one of the other side
     */
    public synchronized byte[] finish(byte[] peerMessage) {
        Objects.requireNonNull(peerMessage, "peerMessage");
        if (done) {
            throw new IllegalStateException("SPAKE2 instance already used");
        }
        done = true;
        byte[] key = nativeFinish(handle, peerMessage);
        if (key == null) {
            throw new IllegalArgumentException("not a SPAKE2 message of the other side");
        }
        return key;
    }

    /** Forgets an exchange that was not finished. */
    @Override
    public synchronized void close() {
        if (!done) {
            done = true;
            nativeCancel(handle);
        }
    }

    private static native byte[] nativeStart(
            boolean server, byte[] password, byte[] clientIdentity, byte[] serverIdentity);

    private static native byte[] nativeFinish(long handle, byte[] peerMessage);

    private static native void nativeCancel(long handle);
}

package io.github.pmeig.spake2;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class Spake2Test {
    private static final byte[] A = "alice".getBytes(UTF_8);
    private static final byte[] B = "bob".getBytes(UTF_8);

    private static byte[][] keys(String clientPassword, String serverPassword) {
        Spake2 client = Spake2.client(clientPassword.getBytes(UTF_8), A, B);
        Spake2 server = Spake2.server(serverPassword.getBytes(UTF_8), A, B);
        return new byte[][] {client.finish(server.message()), server.finish(client.message())};
    }

    @Test
    void shouldAgreeForTheSamePassword() {
        byte[][] keys = keys("123456", "123456");

        assertEquals(32, keys[0].length);
        assertArrayEquals(keys[0], keys[1]);
    }

    @Test
    void shouldDifferForAnotherPassword() {
        byte[][] keys = keys("123456", "123457");

        assertFalse(Arrays.equals(keys[0], keys[1]));
    }

    @Test
    void shouldRefuseAMessageThatIsNotOfTheOtherSide() {
        Spake2 client = Spake2.client("p".getBytes(UTF_8), A, B);

        assertThrows(IllegalArgumentException.class, () -> client.finish(client.message()));
    }

    @Test
    void shouldBeUsedOnce() {
        Spake2 client = Spake2.client("p".getBytes(UTF_8), A, B);
        Spake2 server = Spake2.server("p".getBytes(UTF_8), A, B);
        client.finish(server.message());

        assertThrows(IllegalStateException.class, () -> client.finish(server.message()));
        server.close();
        server.close();
        assertThrows(IllegalStateException.class, () -> server.finish(client.message()));
    }

    @Test
    void shouldRefuseNull() {
        assertThrows(NullPointerException.class, () -> Spake2.client(null, A, B));
    }
}

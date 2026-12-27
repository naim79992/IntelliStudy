package com.example.naim.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class CryptoUtilsTest {

    @Test
    void sha256HexIsDeterministicAnd64Chars() {
        String h1 = CryptoUtils.sha256Hex("intellistudy");
        String h2 = CryptoUtils.sha256Hex("intellistudy");
        String h3 = CryptoUtils.sha256Hex("other");

        assertEquals(64, h1.length());
        assertEquals(h1, h2);
        assertNotEquals(h1, h3);
    }
}

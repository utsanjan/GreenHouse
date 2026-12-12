package com.blog01.greenhouse.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ChatIdsTest {
    @Test
    public void sameIdFromBothSides() {
        assertEquals(ChatIds.of("alice", "bob"), ChatIds.of("bob", "alice"));
        assertEquals("alice_bob", ChatIds.of("bob", "alice"));
    }
}

package com.blog01.greenhouse.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashSet;

public class SearchTokensTest {
    @Test
    public void wordsAreFoldedAndSplit() {
        assertEquals(new LinkedHashSet<>(Arrays.asList("utsanjan", "maity")), SearchTokens.of("Utsanjan  Maity"));
        assertEquals(new LinkedHashSet<>(Arrays.asList("jose", "garcia")), SearchTokens.of("José García"));
        assertEquals(new LinkedHashSet<>(Arrays.asList("o", "brien", "jr")), SearchTokens.of("O'Brien, Jr."));
    }

    @Test
    public void tokensAreSafeDatabaseKeys() {
        for (String word : SearchTokens.of("a.b#c$d[e]f/g h")) {
            assertTrue(word, word.matches("[\\p{L}\\p{N}]+"));
        }
    }

    @Test
    public void longWordsAreTrimmed() {
        String word = SearchTokens.of("x".repeat(60)).iterator().next();
        assertEquals(SearchTokens.MAX_LENGTH, word.length());
    }

    @Test
    public void emptyNames() {
        assertTrue(SearchTokens.of(null).isEmpty());
        assertTrue(SearchTokens.of("  ").isEmpty());
        assertEquals("", SearchTokens.queryWord(""));
    }

    @Test
    public void queryUsesItsFirstWord() {
        assertEquals("uts", SearchTokens.queryWord("  Uts ma"));
        assertEquals("ana", SearchTokens.queryWord("Ána"));
    }
}

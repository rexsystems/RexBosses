package me.rexsystems.rexBosses.util;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextParserTest {

    @Test
    void escapesPlayerValues() {
        String out = TextParser.apply("Hi {player}", Map.of("player", "<red>evil"));
        assertTrue(out.contains("\\<red>"), out);
    }

    @Test
    void keepsRawConfigValues() {
        assertEquals("<red>Boss", TextParser.applyRaw("{name}", Map.of("name", "<red>Boss")));
    }

    @Test
    void legacyColoursBecomeTags() {
        assertTrue(TextParser.normalize("&aHi &#ff0000x").contains("<green>"));
        assertTrue(TextParser.normalize("&#ff0000x").contains("<#ff0000>"));
    }
}

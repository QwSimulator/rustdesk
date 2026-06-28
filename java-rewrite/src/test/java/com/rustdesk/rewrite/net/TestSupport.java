package com.rustdesk.rewrite.net;

import java.util.Arrays;

public final class TestSupport {
    private TestSupport() {
    }

    public static void assertEquals(Object expected, Object actual, String label) {
        if (!expected.equals(actual)) {
            throw new AssertionError(label + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    public static void assertSame(Object expected, Object actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected same object");
        }
    }

    public static void assertNotSame(Object expected, Object actual, String label) {
        if (expected == actual) {
            throw new AssertionError(label + ": expected different objects");
        }
    }

    public static void assertFalse(boolean actual, String label) {
        if (actual) {
            throw new AssertionError(label + ": expected false");
        }
    }

    public static void assertTrue(boolean actual, String label) {
        if (!actual) {
            throw new AssertionError(label + ": expected true");
        }
    }

    public static void assertBytesEquals(byte[] expected, byte[] actual, String label) {
        if (!Arrays.equals(expected, actual)) {
            throw new AssertionError(label + ": expected <" + Arrays.toString(expected) + "> but was <" + Arrays.toString(actual) + ">");
        }
    }

    public static void assertThrows(Class<? extends Throwable> type, ThrowingRunnable action, String label) {
        try {
            action.run();
        } catch (Throwable thrown) {
            if (type.isInstance(thrown)) {
                return;
            }
            throw new AssertionError(label + ": expected " + type.getName() + " but got " + thrown, thrown);
        }
        throw new AssertionError(label + ": expected " + type.getName());
    }

    @FunctionalInterface
    public interface ThrowingRunnable {
        void run() throws Throwable;
    }
}

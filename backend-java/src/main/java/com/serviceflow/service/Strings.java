package com.serviceflow.service;

final class Strings {
    private Strings() {}

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}

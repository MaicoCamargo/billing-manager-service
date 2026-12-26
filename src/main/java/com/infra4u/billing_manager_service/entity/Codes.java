package com.infra4u.billing_manager_service.entity;

import java.util.concurrent.ThreadLocalRandom;

/** Public identifiers: the database id never leaves the service, clients use these codes. */
final class Codes {

    // no 0/O, 1/I/L: codes are read and typed by people
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    private Codes() {
    }

    /** The unique index in the database is what guarantees no duplicate; callers retry on a clash. */
    static String random(String prefix, int chars) {
        final StringBuilder code = new StringBuilder(prefix);
        for (int i = 0; i < chars; i++) {
            code.append(ALPHABET.charAt(ThreadLocalRandom.current().nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}

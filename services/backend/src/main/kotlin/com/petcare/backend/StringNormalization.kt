package com.petcare.backend

/** Matches the Java String.isBlank behavior for text normalized by the backend. */
internal fun String.isJavaBlank(): Boolean = all(Character::isWhitespace)

package com.expensetracker.mail;

/** One email: HTML for mail apps that show it, plain text as a fallback. */
public record EmailMessage(String to, String subject, String html, String text) {
}

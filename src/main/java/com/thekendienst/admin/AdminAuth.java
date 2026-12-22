package com.thekendienst.admin;

/** Simple shared admin token. Security is explicitly out of scope for this kiosk. */
public final class AdminAuth {

    public static final String TOKEN = "kiosk-admin";
    public static final String HEADER = "X-Admin-Token";

    private AdminAuth() {
    }
}

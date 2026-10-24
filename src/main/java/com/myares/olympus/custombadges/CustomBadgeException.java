package com.myares.olympus.custombadges;

/** A refused badge operation; the code goes to the client as-is, the message is shown to the user. */
public class CustomBadgeException extends Exception {
    private final String code;

    public CustomBadgeException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return this.code;
    }
}

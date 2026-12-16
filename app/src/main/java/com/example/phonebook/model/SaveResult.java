package com.example.phonebook.model;

public class SaveResult {
    public enum Status {
        SUCCESS,
        ERROR_DUPLICATE_PHONE,
        ERROR_UNKNOWN
    }

    private final Status status;
    private final long contactId;
    private final String duplicateContactName;

    public SaveResult(Status status, long contactId) {
        this(status, contactId, null);
    }

    public SaveResult(Status status, long contactId, String duplicateContactName) {
        this.status = status;
        this.contactId = contactId;
        this.duplicateContactName = duplicateContactName;
    }

    public Status getStatus() {
        return status;
    }

    public long getContactId() {
        return contactId;
    }

    public String getDuplicateContactName() {
        return duplicateContactName;
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }
}
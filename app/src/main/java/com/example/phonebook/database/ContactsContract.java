package com.example.phonebook.database;

public final class ContactsContract {

    public static final String TABLE_NAME = "contacts";

    public static final String COLUMN_ID = "id";
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_PHONE = "phone";
    public static final String COLUMN_EMAIL = "email";
    public static final String COLUMN_FAVORITE = "favorite";
    public static final String COLUMN_NAME_SEARCH = "name_search";
    public static final String COLUMN_NOTE = "note";

    public static final String CREATE_TABLE =
            "CREATE TABLE contacts (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, " +
                    "phone TEXT NOT NULL UNIQUE, " +
                    "email TEXT, " +
                    "favorite INTEGER NOT NULL DEFAULT 0, " +
                    "name_search TEXT NOT NULL, " +
                    "note TEXT" +
                    ")";

    private ContactsContract() {
    }
}

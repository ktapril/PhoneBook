package com.example.phonebook.database;

public final class ContactsContract {
    private ContactsContract() {}

    public static final String TABLE_NAME = "contacts";

    public static final String COLUMN_ID = "id";
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_PHONE = "phone";
    public static final String COLUMN_EMAIL = "email";
    public static final String COLUMN_FAVORITE = "favorite";
    public static final String COLUMN_NAME_SEARCH = "name_search";

    public static final String CREATE_TABLE =
            "CREATE TABLE " + TABLE_NAME + " (" +
            COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
            COLUMN_NAME + " TEXT NOT NULL, " +
            COLUMN_PHONE + " TEXT NOT NULL UNIQUE, " +
            COLUMN_EMAIL + " TEXT, " +
            COLUMN_FAVORITE + " INTEGER NOT NULL DEFAULT 0, " +
            COLUMN_NAME_SEARCH + " TEXT NOT NULL" +
            ")";
}
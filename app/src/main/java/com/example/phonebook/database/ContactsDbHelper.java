package com.example.phonebook.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber;

import java.util.ArrayList;
import java.util.List;

public class ContactsDbHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "phonebook.db";
    private static final int DATABASE_VERSION = 2;

    public ContactsDbHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(ContactsContract.CREATE_TABLE);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            migratePhonesToE164(db);
        }
    }

    private void migratePhonesToE164(SQLiteDatabase db) {
        PhoneNumberUtil phoneUtil = PhoneNumberUtil.getInstance();

        List<PhoneRecord> records = new ArrayList<>();

        try (Cursor cursor = db.query(
                ContactsContract.TABLE_NAME,
                new String[]{
                        ContactsContract.COLUMN_ID,
                        ContactsContract.COLUMN_PHONE
                },
                null,
                null,
                null,
                null,
                null
        )) {
            while (cursor.moveToNext()) {
                records.add(new PhoneRecord(
                        cursor.getLong(0),
                        cursor.getString(1)
                ));
            }
        }

        for (PhoneRecord record : records) {
            try {
                Phonenumber.PhoneNumber parsed =
                        phoneUtil.parse(record.phone, "RU");

                if (!phoneUtil.isValidNumber(parsed)) {
                    continue;
                }

                String normalized = phoneUtil.format(
                        parsed,
                        PhoneNumberUtil.PhoneNumberFormat.E164
                );

                if (normalized.equals(record.phone)) {
                    continue;
                }

                boolean alreadyExists = false;

                try (Cursor cursor = db.query(
                        ContactsContract.TABLE_NAME,
                        new String[]{ContactsContract.COLUMN_ID},
                        ContactsContract.COLUMN_PHONE + " = ? AND "
                                + ContactsContract.COLUMN_ID + " != ?",
                        new String[]{
                                normalized,
                                String.valueOf(record.id)
                        },
                        null,
                        null,
                        null
                )) {
                    alreadyExists = cursor.moveToFirst();
                }

                if (!alreadyExists) {
                    ContentValues values = new ContentValues();
                    values.put(ContactsContract.COLUMN_PHONE, normalized);

                    db.update(
                            ContactsContract.TABLE_NAME,
                            values,
                            ContactsContract.COLUMN_ID + " = ?",
                            new String[]{String.valueOf(record.id)}
                    );
                }

            } catch (NumberParseException ignored) {
                // Некорректный номер остается без изменений.
            }
        }
    }

    private static class PhoneRecord {
        final long id;
        final String phone;

        PhoneRecord(long id, String phone) {
            this.id = id;
            this.phone = phone;
        }
    }
}
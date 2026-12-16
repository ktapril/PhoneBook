package com.example.phonebook.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import com.example.phonebook.model.Contact;
import com.example.phonebook.model.SaveResult;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ContactRepository {

    private final ContactsDbHelper dbHelper;
    private final PhoneNumberUtil phoneUtil;

    public ContactRepository(Context context) {
        dbHelper = new ContactsDbHelper(context.getApplicationContext());
        phoneUtil = PhoneNumberUtil.getInstance();
    }

    public String normalizePhone(String phone) {
        return normalizePhone(
                phone,
                com.example.phonebook.ui.PhoneNumbers.DEFAULT_REGION
        );
    }

    public String normalizePhone(String phone, String regionCode) {
        return com.example.phonebook.ui.PhoneNumbers.normalizeToE164(
                phone,
                regionCode
        );
    }

    public String formatPhoneForDisplay(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return "";
        }

        try {
            Phonenumber.PhoneNumber parsed =
                    phoneUtil.parse(phone, "RU");

            return phoneUtil.format(
                    parsed,
                    PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL
            );

        } catch (NumberParseException e) {
            return phone;
        }
    }

    private String findDuplicateContactName(String phone, long excludeId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        String selection = ContactsContract.COLUMN_PHONE + " = ?";
        List<String> args = new ArrayList<>();
        args.add(phone);

        if (excludeId > 0) {
            selection += " AND " + ContactsContract.COLUMN_ID + " != ?";
            args.add(String.valueOf(excludeId));
        }

        try (Cursor cursor = db.query(
                ContactsContract.TABLE_NAME,
                new String[]{ContactsContract.COLUMN_NAME},
                selection,
                args.toArray(new String[0]),
                null,
                null,
                null
        )) {
            if (cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        }

        return null;
    }

    private ContentValues createValues(Contact contact, String normalizedPhone) {
        ContentValues values = new ContentValues();

        String name = contact.getName().trim();
        String email = contact.getEmail() == null
                ? ""
                : contact.getEmail().trim().toLowerCase(Locale.ROOT);

        values.put(ContactsContract.COLUMN_NAME, name);
        values.put(ContactsContract.COLUMN_PHONE, normalizedPhone);
        values.put(ContactsContract.COLUMN_EMAIL, email);
        values.put(ContactsContract.COLUMN_FAVORITE, contact.isFavorite() ? 1 : 0);
        values.put(ContactsContract.COLUMN_NAME_SEARCH, name.toLowerCase(Locale.ROOT));

        return values;
    }

    public SaveResult insert(Contact contact) {
        return insert(
                contact,
                com.example.phonebook.ui.PhoneNumbers.DEFAULT_REGION
        );
    }

    public SaveResult insert(Contact contact, String regionCode) {
        String phone = normalizePhone(contact.getPhone(), regionCode);

        if (phone == null) {
            return new SaveResult(SaveResult.Status.ERROR_UNKNOWN, -1);
        }

        String duplicateName = findDuplicateContactName(phone, -1);

        if (duplicateName != null) {
            return new SaveResult(
                    SaveResult.Status.ERROR_DUPLICATE_PHONE,
                    -1,
                    duplicateName
            );
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();

        try {
            long id = db.insertOrThrow(
                    ContactsContract.TABLE_NAME,
                    null,
                    createValues(contact, phone)
            );

            return new SaveResult(SaveResult.Status.SUCCESS, id);

        } catch (SQLiteConstraintException e) {
            duplicateName = findDuplicateContactName(phone, -1);

            return new SaveResult(
                    SaveResult.Status.ERROR_DUPLICATE_PHONE,
                    -1,
                    duplicateName
            );

        } catch (Exception e) {
            return new SaveResult(SaveResult.Status.ERROR_UNKNOWN, -1);
        }
    }

    public SaveResult update(Contact contact) {
        return update(
                contact,
                com.example.phonebook.ui.PhoneNumbers.DEFAULT_REGION
        );
    }

    public SaveResult update(Contact contact, String regionCode) {
        String phone = normalizePhone(contact.getPhone(), regionCode);

        if (phone == null) {
            return new SaveResult(SaveResult.Status.ERROR_UNKNOWN, -1);
        }

        String duplicateName = findDuplicateContactName(
                phone,
                contact.getId()
        );

        if (duplicateName != null) {
            return new SaveResult(
                    SaveResult.Status.ERROR_DUPLICATE_PHONE,
                    -1,
                    duplicateName
            );
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();

        try {
            int rows = db.update(
                    ContactsContract.TABLE_NAME,
                    createValues(contact, phone),
                    ContactsContract.COLUMN_ID + " = ?",
                    new String[]{String.valueOf(contact.getId())}
            );

            if (rows > 0) {
                return new SaveResult(
                        SaveResult.Status.SUCCESS,
                        contact.getId()
                );
            }

            return new SaveResult(SaveResult.Status.ERROR_UNKNOWN, -1);

        } catch (SQLiteConstraintException e) {
            duplicateName = findDuplicateContactName(
                    phone,
                    contact.getId()
            );

            return new SaveResult(
                    SaveResult.Status.ERROR_DUPLICATE_PHONE,
                    -1,
                    duplicateName
            );

        } catch (Exception e) {
            return new SaveResult(SaveResult.Status.ERROR_UNKNOWN, -1);
        }
    }

    public List<Contact> getContacts(String query, boolean favoritesOnly) {
        List<Contact> contacts = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        StringBuilder selection = new StringBuilder("1 = 1");
        List<String> args = new ArrayList<>();

        if (favoritesOnly) {
            selection.append(" AND ")
                    .append(ContactsContract.COLUMN_FAVORITE)
                    .append(" = 1");
        }

        if (query != null && !query.trim().isEmpty()) {
            String search = query.trim().toLowerCase(Locale.ROOT);
            String digits = query.replaceAll("\\D", "");

            if (digits.isEmpty()) {
                selection.append(" AND ")
                        .append(ContactsContract.COLUMN_NAME_SEARCH)
                        .append(" LIKE ?");
                args.add("%" + search + "%");
            } else {
                selection.append(" AND (")
                        .append(ContactsContract.COLUMN_NAME_SEARCH)
                        .append(" LIKE ? OR ")
                        .append(ContactsContract.COLUMN_PHONE)
                        .append(" LIKE ?");

                args.add("%" + search + "%");
                args.add("%" + digits + "%");

                if (digits.length() == 11 && digits.startsWith("8")) {
                    selection.append(" OR ")
                            .append(ContactsContract.COLUMN_PHONE)
                            .append(" LIKE ?");
                    args.add("%7" + digits.substring(1) + "%");
                } else if (digits.length() == 10) {
                    selection.append(" OR ")
                            .append(ContactsContract.COLUMN_PHONE)
                            .append(" LIKE ?");
                    args.add("%7" + digits + "%");
                }

                selection.append(")");
            }
        }

        String[] columns = {
                ContactsContract.COLUMN_ID,
                ContactsContract.COLUMN_NAME,
                ContactsContract.COLUMN_PHONE,
                ContactsContract.COLUMN_EMAIL,
                ContactsContract.COLUMN_FAVORITE
        };

        try (Cursor cursor = db.query(
                ContactsContract.TABLE_NAME,
                columns,
                selection.toString(),
                args.toArray(new String[0]),
                null,
                null,
                ContactsContract.COLUMN_NAME_SEARCH + " COLLATE NOCASE ASC"
        )) {
            while (cursor.moveToNext()) {
                contacts.add(new Contact(
                        cursor.getLong(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getInt(4) == 1
                ));
            }
        }

        return contacts;
    }
    public Contact getContactById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        try (Cursor cursor = db.query(
                ContactsContract.TABLE_NAME,
                null,
                ContactsContract.COLUMN_ID + " = ?",
                new String[]{String.valueOf(id)},
                null,
                null,
                null
        )) {
            if (cursor.moveToFirst()) {
                return new Contact(
                        cursor.getLong(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_NAME)),
                        cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_PHONE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_EMAIL)),
                        cursor.getInt(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_FAVORITE)) == 1
                );
            }
        }

        return null;
    }

    public boolean setFavorite(long id, boolean favorite) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(ContactsContract.COLUMN_FAVORITE, favorite ? 1 : 0);

        return db.update(
                ContactsContract.TABLE_NAME,
                values,
                ContactsContract.COLUMN_ID + " = ?",
                new String[]{String.valueOf(id)}
        ) > 0;
    }

    public int deleteContacts(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        int deleted = 0;

        db.beginTransaction();

        try {
            for (Long id : ids) {
                if (id == null || id <= 0) {
                    continue;
                }

                deleted += db.delete(
                        ContactsContract.TABLE_NAME,
                        ContactsContract.COLUMN_ID + " = ?",
                        new String[]{String.valueOf(id)}
                );
            }

            db.setTransactionSuccessful();

        } finally {
            db.endTransaction();
        }

        return deleted;
    }
    public boolean delete(long id) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();

        return db.delete(
                ContactsContract.TABLE_NAME,
                ContactsContract.COLUMN_ID + " = ?",
                new String[]{String.valueOf(id)}
        ) > 0;
    }

    public void close() {
        dbHelper.close();
    }
}
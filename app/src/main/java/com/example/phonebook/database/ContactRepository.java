package com.example.phonebook.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import com.example.phonebook.model.Contact;
import com.example.phonebook.model.SaveResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ContactRepository {

    private final ContactsDbHelper dbHelper;

    public ContactRepository(Context context) {
        dbHelper = new ContactsDbHelper(context.getApplicationContext());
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
            com.google.i18n.phonenumbers.Phonenumber.PhoneNumber parsed =
                    com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance()
                            .parse(phone, "RU");

            return com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance()
                    .format(
                            parsed,
                            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL
                    );

        } catch (com.google.i18n.phonenumbers.NumberParseException e) {
            return phone;
        }
    }

    private String findDuplicateContactName(
            SQLiteDatabase db,
            String phone,
            long excludeId
    ) {
        String sql =
                "SELECT name FROM contacts " +
                "WHERE phone = ? AND (? <= 0 OR id != ?) " +
                "UNION ALL " +
                "SELECT c.name FROM contact_phones cp " +
                "INNER JOIN contacts c ON c.id = cp.contact_id " +
                "WHERE cp.phone = ? AND (? <= 0 OR c.id != ?) " +
                "LIMIT 1";

        String[] args = {
                phone,
                String.valueOf(excludeId),
                String.valueOf(excludeId),
                phone,
                String.valueOf(excludeId),
                String.valueOf(excludeId)
        };

        try (Cursor cursor = db.rawQuery(sql, args)) {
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
        values.put(ContactsContract.COLUMN_NOTE, contact.getNote());

        return values;
    }

    public SaveResult insert(Contact contact) {
        return insert(
                contact,
                com.example.phonebook.ui.PhoneNumbers.DEFAULT_REGION
        );
    }

    public SaveResult insert(Contact contact, String regionCode) {
        return saveContact(contact, regionCode, false);
    }

    public SaveResult update(Contact contact) {
        return update(
                contact,
                com.example.phonebook.ui.PhoneNumbers.DEFAULT_REGION
        );
    }

    public SaveResult update(Contact contact, String regionCode) {
        return saveContact(contact, regionCode, true);
    }

    private SaveResult saveContact(
            Contact contact,
            String regionCode,
            boolean updating
    ) {
        String primaryPhone = normalizePhone(contact.getPhone(), regionCode);

        if (primaryPhone == null) {
            return new SaveResult(SaveResult.Status.ERROR_UNKNOWN, -1);
        }

        List<String> normalizedAdditionalPhones = new ArrayList<>();
        Set<String> allPhones = new HashSet<>();
        allPhones.add(primaryPhone);

        for (String rawPhone : contact.getAdditionalPhones()) {
            if (rawPhone == null || rawPhone.trim().isEmpty()) {
                continue;
            }

            String normalized = normalizePhone(rawPhone, regionCode);

            if (normalized == null || !allPhones.add(normalized)) {
                return new SaveResult(
                        SaveResult.Status.ERROR_DUPLICATE_PHONE,
                        -1,
                        contact.getName()
                );
            }

            normalizedAdditionalPhones.add(normalized);
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        long excludeId = updating ? contact.getId() : -1L;

        db.beginTransaction();

        try {
            for (String phone : allPhones) {
                String duplicateName = findDuplicateContactName(
                        db,
                        phone,
                        excludeId
                );

                if (duplicateName != null) {
                    return new SaveResult(
                            SaveResult.Status.ERROR_DUPLICATE_PHONE,
                            -1,
                            duplicateName
                    );
                }
            }

            long contactId;

            if (updating) {
                int rows = db.update(
                        ContactsContract.TABLE_NAME,
                        createValues(contact, primaryPhone),
                        ContactsContract.COLUMN_ID + " = ?",
                        new String[]{String.valueOf(contact.getId())}
                );

                if (rows == 0) {
                    return new SaveResult(SaveResult.Status.ERROR_UNKNOWN, -1);
                }

                contactId = contact.getId();

                db.delete(
                        "contact_phones",
                        "contact_id = ?",
                        new String[]{String.valueOf(contactId)}
                );

            } else {
                contactId = db.insertOrThrow(
                        ContactsContract.TABLE_NAME,
                        null,
                        createValues(contact, primaryPhone)
                );
            }

            for (String phone : normalizedAdditionalPhones) {
                ContentValues values = new ContentValues();
                values.put("contact_id", contactId);
                values.put("phone", phone);

                db.insertOrThrow("contact_phones", null, values);
            }

            db.setTransactionSuccessful();

            return new SaveResult(
                    SaveResult.Status.SUCCESS,
                    contactId
            );

        } catch (SQLiteConstraintException e) {
            return new SaveResult(
                    SaveResult.Status.ERROR_DUPLICATE_PHONE,
                    -1,
                    null
            );

        } catch (Exception e) {
            return new SaveResult(SaveResult.Status.ERROR_UNKNOWN, -1);

        } finally {
            db.endTransaction();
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
                        .append(" LIKE ? OR EXISTS (")
                        .append("SELECT 1 FROM contact_phones cp ")
                        .append("WHERE cp.contact_id = contacts.id ")
                        .append("AND cp.phone LIKE ?))");

                args.add("%" + search + "%");
                args.add("%" + digits + "%");
                args.add("%" + digits + "%");

                if (digits.length() == 11 && digits.startsWith("8")) {
                    String alternative = "7" + digits.substring(1);
                    selection.append(" OR ")
                            .append(ContactsContract.COLUMN_PHONE)
                            .append(" LIKE ? OR EXISTS (")
                            .append("SELECT 1 FROM contact_phones cp ")
                            .append("WHERE cp.contact_id = contacts.id ")
                            .append("AND cp.phone LIKE ?)");

                    args.add("%" + alternative + "%");
                    args.add("%" + alternative + "%");

                } else if (digits.length() == 10) {
                    String alternative = "7" + digits;
                    selection.append(" OR ")
                            .append(ContactsContract.COLUMN_PHONE)
                            .append(" LIKE ? OR EXISTS (")
                            .append("SELECT 1 FROM contact_phones cp ")
                            .append("WHERE cp.contact_id = contacts.id ")
                            .append("AND cp.phone LIKE ?)");

                    args.add("%" + alternative + "%");
                    args.add("%" + alternative + "%");
                }

                selection.append(")");
            }
        }

        String[] columns = {
                ContactsContract.COLUMN_ID,
                ContactsContract.COLUMN_NAME,
                ContactsContract.COLUMN_PHONE,
                ContactsContract.COLUMN_EMAIL,
                ContactsContract.COLUMN_FAVORITE,
                ContactsContract.COLUMN_NOTE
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
                        cursor.getInt(4) == 1,
                        cursor.getString(5),
                        null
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
                List<String> additionalPhones = new ArrayList<>();

                try (Cursor phoneCursor = db.query(
                        "contact_phones",
                        new String[]{"phone"},
                        "contact_id = ?",
                        new String[]{String.valueOf(id)},
                        null,
                        null,
                        "id ASC"
                )) {
                    while (phoneCursor.moveToNext()) {
                        additionalPhones.add(phoneCursor.getString(0));
                    }
                }

                return new Contact(
                        cursor.getLong(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_NAME)),
                        cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_PHONE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_EMAIL)),
                        cursor.getInt(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_FAVORITE)) == 1,
                        cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.COLUMN_NOTE)),
                        additionalPhones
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

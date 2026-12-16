package com.example.phonebook.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.phonebook.R;
import com.example.phonebook.database.ContactRepository;
import com.example.phonebook.model.Contact;
import com.example.phonebook.model.Country;
import com.example.phonebook.model.SaveResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AddEditContactActivity extends AppCompatActivity {

    public static final String EXTRA_CONTACT_ID = "contact_id";
    private static final long NEW_CONTACT_ID = -1L;

    private EditText editName;
    private EditText editPhone;
    private EditText editEmail;
    private EditText editNote;

    private TextView textTitle;
    private TextView textError;
    private TextView buttonCountrySelector;
    private TextView textPhoneRegionSuggestion;

    private CheckBox checkboxFavorite;
    private LinearLayout additionalPhonesContainer;
    private Button buttonDelete;

    private final List<EditText> additionalPhoneFields = new ArrayList<>();

    private ContactRepository repository;
    private PhoneTextWatcher phoneTextWatcher;

    private long contactId = NEW_CONTACT_ID;
    private String selectedRegion = PhoneNumbers.DEFAULT_REGION;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_edit_contact);

        repository = new ContactRepository(this);

        editName = findViewById(R.id.edit_name);
        editPhone = findViewById(R.id.edit_phone);
        editEmail = findViewById(R.id.edit_email);
        editNote = findViewById(R.id.edit_note);

        textTitle = findViewById(R.id.text_form_title);
        textError = findViewById(R.id.text_save_error);
        buttonCountrySelector = findViewById(R.id.button_country_selector);
        textPhoneRegionSuggestion = findViewById(R.id.text_phone_region_suggestion);

        checkboxFavorite = findViewById(R.id.checkbox_favorite);
        additionalPhonesContainer = findViewById(R.id.additional_phones_container);
        buttonDelete = findViewById(R.id.button_delete);

        contactId = getIntent().getLongExtra(EXTRA_CONTACT_ID, NEW_CONTACT_ID);

        if (contactId != NEW_CONTACT_ID) {
            loadContact();

            if (isFinishing()) {
                return;
            }

            buttonDelete.setVisibility(View.VISIBLE);
            buttonDelete.setOnClickListener(v -> confirmDelete());
        } else {
            buttonDelete.setVisibility(View.GONE);
        }

        updateCountrySelector();

        phoneTextWatcher = new PhoneTextWatcher(
                editPhone,
                selectedRegion,
                new PhoneTextWatcher.Listener() {
                    @Override
                    public void onRegionAutoDetected(String regionCode) {
                        if (regionCode == null) {
                            return;
                        }

                        selectedRegion = regionCode;
                        updateCountrySelector();
                        hideRegionSuggestion();
                    }

                    @Override
                    public void onSuggestion(String regionOrNull) {
                        showRegionSuggestion(regionOrNull);
                    }
                }
        );

        editPhone.addTextChangedListener(phoneTextWatcher);

        buttonCountrySelector.setOnClickListener(v ->
                new CountryPickerDialog(this).show(country -> {
                    if (country == null) {
                        return;
                    }

                    selectedRegion = country.getRegionCode();
                    phoneTextWatcher.setRegion(selectedRegion);
                    updateCountrySelector();
                    hideRegionSuggestion();
                })
        );

        findViewById(R.id.button_add_phone).setOnClickListener(v ->
                addAdditionalPhoneField("")
        );

        findViewById(R.id.button_cancel).setOnClickListener(v -> finish());
        findViewById(R.id.button_save).setOnClickListener(v -> saveContact());
    }

    private void loadContact() {
        Contact contact = repository.getContactById(contactId);

        if (contact == null) {
            finish();
            return;
        }

        textTitle.setText("Редактировать контакт");

        selectedRegion = PhoneNumbers.regionFromE164(contact.getPhone());

        editName.setText(contact.getName());
        editPhone.setText(PhoneNumbers.formatInternational(contact.getPhone()));
        editEmail.setText(contact.getEmail());
        editNote.setText(contact.getNote());

        checkboxFavorite.setChecked(contact.isFavorite());

        for (String phone : contact.getAdditionalPhones()) {
            addAdditionalPhoneField(
                    PhoneNumbers.formatInternational(phone)
            );
        }
    }

    private void addAdditionalPhoneField(String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowParams.topMargin = dp(8);
        row.setLayoutParams(rowParams);

        EditText phoneField = new EditText(this);
        phoneField.setSingleLine(true);
        phoneField.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        phoneField.setHint("Дополнительный номер");
        phoneField.setText(value);
        phoneField.setTextColor(getColor(R.color.graphite));
        phoneField.setHintTextColor(getColor(R.color.hint_soft));
        phoneField.setBackgroundResource(R.drawable.bg_search_field);
        phoneField.setPadding(dp(14), dp(12), dp(14), dp(12));
        phoneField.setTypeface(editPhone.getTypeface());
        phoneField.setFilters(new InputFilter[]{
                new InputFilter.LengthFilter(30)
        });

        LinearLayout.LayoutParams phoneParams = new LinearLayout.LayoutParams(
                0,
                dp(52),
                1
        );
        phoneField.setLayoutParams(phoneParams);

        Button removeButton = new Button(this);
        removeButton.setText("×");
        removeButton.setTextSize(22);
        removeButton.setTextColor(getColor(R.color.graphite));
        removeButton.setAllCaps(false);
        removeButton.setBackgroundResource(R.drawable.bg_button_glass_light);
        removeButton.setMinWidth(dp(48));
        removeButton.setMinimumWidth(dp(48));
        removeButton.setPadding(0, 0, 0, 0);
        removeButton.setElevation(dp(3));

        removeButton.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.92f).scaleY(0.92f)
                        .setDuration(100).start();
            } else if (event.getAction() == android.view.MotionEvent.ACTION_UP
                    || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(140).start();
            }
            return false;
        });

        LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(
                dp(48),
                dp(48)
        );
        removeParams.leftMargin = dp(6);
        removeButton.setLayoutParams(removeParams);

        removeButton.setOnClickListener(v -> {
            additionalPhonesContainer.removeView(row);
            additionalPhoneFields.remove(phoneField);
        });

        row.addView(phoneField);
        row.addView(removeButton);
        additionalPhonesContainer.addView(row);

        additionalPhoneFields.add(phoneField);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void updateCountrySelector() {
        Country country = Country.forRegion(selectedRegion);

        if (country == null) {
            selectedRegion = PhoneNumbers.DEFAULT_REGION;
            country = Country.forRegion(selectedRegion);
        }

        if (country != null) {
            buttonCountrySelector.setText(
                    country.getFlag()
                            + " "
                            + country.getDisplayName()
                            + " (+"
                            + country.getCallingCode()
                            + ")"
            );
        }
    }

    private void showRegionSuggestion(String regionOrNull) {
        if (regionOrNull == null) {
            hideRegionSuggestion();
            return;
        }

        Country suggestedCountry = Country.forRegion(regionOrNull);

        if (suggestedCountry == null) {
            hideRegionSuggestion();
            return;
        }

        textPhoneRegionSuggestion.setText(
                "Похоже, это номер другой страны: "
                        + suggestedCountry.getFlag()
                        + " "
                        + suggestedCountry.getDisplayName()
                        + ". Нажмите, чтобы сменить страну."
        );

        textPhoneRegionSuggestion.setVisibility(View.VISIBLE);
        textPhoneRegionSuggestion.setOnClickListener(v -> {
            selectedRegion = suggestedCountry.getRegionCode();
            phoneTextWatcher.setRegion(selectedRegion);
            updateCountrySelector();
            hideRegionSuggestion();
        });
    }

    private void hideRegionSuggestion() {
        textPhoneRegionSuggestion.setVisibility(View.GONE);
        textPhoneRegionSuggestion.setOnClickListener(null);
    }

    private void saveContact() {
        String name = editName.getText().toString().trim();
        String phone = editPhone.getText().toString().trim();
        String email = editEmail.getText().toString().trim()
                .toLowerCase(Locale.ROOT);
        String note = editNote.getText().toString().trim();

        textError.setVisibility(View.GONE);
        editName.setError(null);
        editPhone.setError(null);
        editEmail.setError(null);

        for (EditText field : additionalPhoneFields) {
            field.setError(null);
        }

        if (name.isEmpty() || name.length() > 100) {
            editName.setError("Введите имя (не более 100 символов)");
            editName.requestFocus();
            return;
        }

        if (repository.normalizePhone(phone, selectedRegion) == null) {
            editPhone.setError("Проверьте номер телефона и международный код");
            editPhone.requestFocus();
            return;
        }

        if (!email.isEmpty() && !isValidEmail(email)) {
            editEmail.setError("Укажите корректный email");
            editEmail.requestFocus();
            return;
        }

        List<String> additionalPhones = new ArrayList<>();

        for (EditText field : additionalPhoneFields) {
            String additionalPhone = field.getText().toString().trim();

            if (additionalPhone.isEmpty()) {
                continue;
            }

            if (repository.normalizePhone(
                    additionalPhone,
                    PhoneNumbers.DEFAULT_REGION
            ) == null) {
                field.setError("Проверьте номер телефона");
                field.requestFocus();
                return;
            }

            additionalPhones.add(additionalPhone);
        }

        Contact contact = new Contact(
                contactId,
                name,
                phone,
                email,
                checkboxFavorite.isChecked(),
                note.isEmpty() ? null : note,
                additionalPhones
        );

        SaveResult result = contactId == NEW_CONTACT_ID
                ? repository.insert(contact, selectedRegion)
                : repository.update(contact, selectedRegion);

        if (result.getStatus() == SaveResult.Status.SUCCESS) {
            setResult(RESULT_OK);
            finish();

        } else if (result.getStatus() == SaveResult.Status.ERROR_DUPLICATE_PHONE) {
            textError.setText(result.getDuplicateContactName() == null
                    ? "Один из номеров уже используется в телефонной книге или повторяется в этом контакте."
                    : "Один из номеров уже принадлежит контакту: "
                            + result.getDuplicateContactName());

            textError.setVisibility(View.VISIBLE);

        } else {
            textError.setText("Не удалось сохранить контакт. Попробуйте еще раз.");
            textError.setVisibility(View.VISIBLE);
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Удалить контакт?")
                .setMessage("Контакт и все его дополнительные номера будут удалены.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (dialog, which) -> deleteContact())
                .show();
    }

    private void deleteContact() {
        if (repository.delete(contactId)) {
            setResult(RESULT_OK);
            finish();
        } else {
            textError.setText("Не удалось удалить контакт. Попробуйте еще раз.");
            textError.setVisibility(View.VISIBLE);
        }
    }

    private boolean isValidEmail(String email) {
        return email != null
                && email.length() <= 150
                && android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches();
    }

    @Override
    protected void onDestroy() {
        if (repository != null) {
            repository.close();
        }

        super.onDestroy();
    }
}

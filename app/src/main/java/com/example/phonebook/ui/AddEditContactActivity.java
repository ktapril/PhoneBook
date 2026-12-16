package com.example.phonebook.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.phonebook.R;
import com.example.phonebook.database.ContactRepository;
import com.example.phonebook.model.Contact;
import com.example.phonebook.model.Country;
import com.example.phonebook.model.SaveResult;

import java.util.Locale;

public class AddEditContactActivity extends AppCompatActivity {

    public static final String EXTRA_CONTACT_ID = "contact_id";
    private static final long NEW_CONTACT_ID = -1L;

    private EditText editName;
    private EditText editPhone;
    private EditText editEmail;
    private TextView textTitle;
    private TextView textError;
    private TextView buttonCountrySelector;
    private TextView textPhoneRegionSuggestion;

    private ContactRepository repository;
    private PhoneTextWatcher phoneTextWatcher;

    private long contactId = NEW_CONTACT_ID;
    private boolean favorite = false;
    private String selectedRegion = PhoneNumbers.DEFAULT_REGION;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_edit_contact);

        repository = new ContactRepository(this);

        editName = findViewById(R.id.edit_name);
        editPhone = findViewById(R.id.edit_phone);
        editEmail = findViewById(R.id.edit_email);
        textTitle = findViewById(R.id.text_form_title);
        textError = findViewById(R.id.text_save_error);
        buttonCountrySelector = findViewById(R.id.button_country_selector);
        textPhoneRegionSuggestion = findViewById(R.id.text_phone_region_suggestion);

        contactId = getIntent().getLongExtra(EXTRA_CONTACT_ID, NEW_CONTACT_ID);

        if (contactId != NEW_CONTACT_ID) {
            loadContact();

            if (isFinishing()) {
                return;
            }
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

        findViewById(R.id.button_cancel).setOnClickListener(v -> finish());
        findViewById(R.id.button_save).setOnClickListener(v -> saveContact());
    }

    private void loadContact() {
        Contact contact = repository.getContactById(contactId);

        if (contact == null) {
            finish();
            return;
        }

        favorite = contact.isFavorite();
        textTitle.setText("Редактировать контакт");

        selectedRegion = PhoneNumbers.regionFromE164(contact.getPhone());

        editName.setText(contact.getName());
        editPhone.setText(PhoneNumbers.formatInternational(contact.getPhone()));
        editEmail.setText(contact.getEmail());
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

        textError.setVisibility(View.GONE);
        editName.setError(null);
        editPhone.setError(null);
        editEmail.setError(null);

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

        Contact contact = new Contact(
                contactId,
                name,
                phone,
                email,
                favorite
        );

        SaveResult result = contactId == NEW_CONTACT_ID
                ? repository.insert(contact, selectedRegion)
                : repository.update(contact, selectedRegion);

        if (result.getStatus() == SaveResult.Status.SUCCESS) {
            setResult(RESULT_OK);
            finish();

        } else if (result.getStatus() == SaveResult.Status.ERROR_DUPLICATE_PHONE) {
            String owner = result.getDuplicateContactName();

            editPhone.setError("Этот номер уже занят");
            textError.setText(owner == null
                    ? "Такой номер уже есть в телефонной книге."
                    : "Этот номер уже принадлежит контакту: " + owner);
            textError.setVisibility(View.VISIBLE);
            editPhone.requestFocus();

        } else {
            textError.setText("Не удалось сохранить контакт. Попробуйте еще раз.");
            textError.setVisibility(View.VISIBLE);
        }
    }

    private boolean isValidEmail(String email) {
        if (email == null || email.length() > 150) {
            return false;
        }

        return email.matches(
                "^[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+(?:\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*@" +
                "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?" +
                "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*" +
                "\\.[A-Za-z]{2,}$"
        );
    }

    @Override
    protected void onDestroy() {
        if (repository != null) {
            repository.close();
        }

        super.onDestroy();
    }
}
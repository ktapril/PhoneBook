package com.example.phonebook;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.phonebook.database.ContactRepository;
import com.example.phonebook.model.Contact;
import com.example.phonebook.ui.AddEditContactActivity;
import com.example.phonebook.ui.ContactAdapter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity
        implements ContactAdapter.OnContactClickListener {

    private static final int REQUEST_ADD_EDIT = 100;

    private ContactRepository repository;
    private ContactAdapter adapter;

    private EditText editSearch;
    private TextView tabAll;
    private TextView tabFavorites;
    private TextView emptyTitle;
    private TextView emptyBody;

    private LinearLayout layoutEmpty;
    private LinearLayout layoutSelection;
    private RecyclerView recyclerContacts;

    private TextView textSelectionCount;
    private TextView buttonSelectAll;
    private TextView buttonDeleteSelected;
    private TextView buttonCancelSelection;

    private boolean favoritesOnly = false;
    private boolean selectionMode = false;

    private final Set<Long> selectedContactIds = new HashSet<>();
    private final List<Contact> displayedContacts = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        repository = new ContactRepository(this);

        editSearch = findViewById(R.id.edit_search);
        tabAll = findViewById(R.id.tab_all);
        tabFavorites = findViewById(R.id.tab_favorites);

        layoutEmpty = findViewById(R.id.layout_empty);
        layoutSelection = findViewById(R.id.layout_selection);
        recyclerContacts = findViewById(R.id.recycler_contacts);

        emptyTitle = findViewById(R.id.text_empty_title);
        emptyBody = findViewById(R.id.text_empty_body);

        textSelectionCount = findViewById(R.id.text_selection_count);
        buttonSelectAll = findViewById(R.id.button_select_all);
        buttonDeleteSelected = findViewById(R.id.button_delete_selected);
        buttonCancelSelection = findViewById(R.id.button_cancel_selection);

        recyclerContacts.setLayoutManager(new LinearLayoutManager(this));
        recyclerContacts.setNestedScrollingEnabled(false);

        adapter = new ContactAdapter(this);
        recyclerContacts.setAdapter(adapter);

        View buttonAddContact = findViewById(R.id.button_add_contact);
        applyPressAnimation(buttonAddContact);
        applyPressAnimation(tabAll);
        applyPressAnimation(tabFavorites);
        applyPressAnimation(buttonSelectAll);
        applyPressAnimation(buttonDeleteSelected);
        applyPressAnimation(buttonCancelSelection);

        buttonAddContact.setOnClickListener(v -> openContactForm(-1));

        tabAll.setOnClickListener(v -> {
            exitSelectionMode();
            favoritesOnly = false;
            updateTabs();
            refreshContacts();
        });

        tabFavorites.setOnClickListener(v -> {
            exitSelectionMode();
            favoritesOnly = true;
            updateTabs();
            refreshContacts();
        });

        editSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after
            ) {}

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count
            ) {
                if (selectionMode) {
                    exitSelectionMode();
                }

                refreshContacts();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        buttonSelectAll.setOnClickListener(v -> selectAllContacts());

        buttonDeleteSelected.setOnClickListener(v -> confirmDeleteSelected());

        buttonCancelSelection.setOnClickListener(v -> exitSelectionMode());

        updateTabs();
        refreshContacts();
    }

    private void applyPressAnimation(View view) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    v.animate()
                            .scaleX(0.96f)
                            .scaleY(0.96f)
                            .alpha(0.88f)
                            .setDuration(100)
                            .start();
                    break;

                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(160)
                            .start();
                    break;
            }
            return false;
        });
    }
    private void updateTabs() {
        tabAll.setBackgroundResource(
                favoritesOnly
                        ? R.drawable.bg_tab_inactive
                        : R.drawable.bg_tab_active
        );

        tabFavorites.setBackgroundResource(
                favoritesOnly
                        ? R.drawable.bg_tab_active
                        : R.drawable.bg_tab_inactive
        );

        tabAll.setTextColor(getColor(
                favoritesOnly ? R.color.muted : R.color.pink
        ));

        tabFavorites.setTextColor(getColor(
                favoritesOnly ? R.color.pink : R.color.muted
        ));
    }

    private void refreshContacts() {
        if (repository == null || adapter == null) {
            return;
        }

        String query = editSearch.getText().toString();
        List<Contact> contacts = repository.getContacts(query, favoritesOnly);

        displayedContacts.clear();
        displayedContacts.addAll(contacts);

        if (selectionMode) {
            Set<Long> visibleIds = new HashSet<>();

            for (Contact contact : contacts) {
                visibleIds.add(contact.getId());
            }

            selectedContactIds.retainAll(visibleIds);

            if (selectedContactIds.isEmpty()) {
                exitSelectionMode();
            }
        }

        adapter.setContacts(contacts);
        adapter.setSelectionMode(selectionMode);
        adapter.setSelectedIds(selectedContactIds);

        updateSelectionPanel();

        boolean isEmpty = contacts.isEmpty();

        recyclerContacts.setVisibility(
                isEmpty ? View.GONE : View.VISIBLE
        );

        layoutEmpty.setVisibility(
                isEmpty ? View.VISIBLE : View.GONE
        );

        if (isEmpty) {
            if (favoritesOnly && query.trim().isEmpty()) {
                emptyTitle.setText("В избранном пока пусто");
                emptyBody.setText(
                        "Отмечайте контакты звездочкой, чтобы добавить их сюда"
                );
            } else if (!query.trim().isEmpty()) {
                emptyTitle.setText("Ничего не найдено");
                emptyBody.setText("Попробуйте изменить поисковый запрос");
            } else {
                emptyTitle.setText(R.string.empty_title);
                emptyBody.setText(R.string.empty_body);
            }
        }
    }

    private void updateSelectionPanel() {
        layoutSelection.setVisibility(
                selectionMode ? View.VISIBLE : View.GONE
        );

        textSelectionCount.setText(
                "Выбрано: " + selectedContactIds.size()
        );

        buttonDeleteSelected.setEnabled(!selectedContactIds.isEmpty());
        buttonDeleteSelected.setAlpha(
                selectedContactIds.isEmpty() ? 0.5f : 1f
        );

        buttonSelectAll.setText(
                selectedContactIds.size() == displayedContacts.size()
                        ? "Выбрать все"
                        : "Выбрать все"
        );
    }

    private void enterSelectionMode(Contact contact) {
        selectionMode = true;
        selectedContactIds.clear();
        selectedContactIds.add(contact.getId());

        adapter.setSelectionMode(true);
        adapter.setSelectedIds(selectedContactIds);

        updateSelectionPanel();
    }

    private void exitSelectionMode() {
        selectionMode = false;
        selectedContactIds.clear();

        if (adapter != null) {
            adapter.setSelectionMode(false);
            adapter.setSelectedIds(selectedContactIds);
        }

        if (layoutSelection != null) {
            updateSelectionPanel();
        }
    }

    private void toggleSelection(Contact contact) {
        if (selectedContactIds.contains(contact.getId())) {
            selectedContactIds.remove(contact.getId());
        } else {
            selectedContactIds.add(contact.getId());
        }

        if (selectedContactIds.isEmpty()) {
            exitSelectionMode();
            return;
        }

        adapter.setSelectedIds(selectedContactIds);
        updateSelectionPanel();
    }

    private void selectAllContacts() {
        if (!selectionMode) {
            return;
        }

        for (Contact contact : displayedContacts) {
            selectedContactIds.add(contact.getId());
        }

        adapter.setSelectedIds(selectedContactIds);
        updateSelectionPanel();
    }

    private void confirmDeleteSelected() {
        if (selectedContactIds.isEmpty()) {
            return;
        }

        int count = selectedContactIds.size();

        new AlertDialog.Builder(this)
                .setTitle("Удалить выбранные контакты?")
                .setMessage(
                        "Будет удалено контактов: " + count
                                + ". Это действие нельзя отменить."
                )
                .setPositiveButton("Удалить", (dialog, which) -> {
                    List<Long> ids = new ArrayList<>(selectedContactIds);
                    int deleted = repository.deleteContacts(ids);

                    exitSelectionMode();
                    refreshContacts();

                    if (deleted > 0) {
                        Toast.makeText(
                                this,
                                "Удалено контактов: " + deleted,
                                Toast.LENGTH_SHORT
                        ).show();
                    } else {
                        Toast.makeText(
                                this,
                                "Не удалось удалить контакты",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void openContactForm(long contactId) {
        Intent intent = new Intent(this, AddEditContactActivity.class);
        intent.putExtra(AddEditContactActivity.EXTRA_CONTACT_ID, contactId);
        startActivityForResult(intent, REQUEST_ADD_EDIT);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (repository != null) {
            refreshContacts();
        }
    }

    @Override
    public void onContactClick(Contact contact) {
        if (selectionMode) {
            toggleSelection(contact);
        } else {
            openContactForm(contact.getId());
        }
    }

    @Override
    public void onContactLongClick(Contact contact) {
        if (!selectionMode) {
            enterSelectionMode(contact);
        } else {
            toggleSelection(contact);
        }
    }

    @Override
    public void onFavoriteClick(Contact contact) {
        if (selectionMode) {
            return;
        }

        boolean updated = repository.setFavorite(
                contact.getId(),
                !contact.isFavorite()
        );

        if (updated) {
            refreshContacts();
        } else {
            Toast.makeText(
                    this,
                    "Не удалось изменить избранное",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (repository != null) {
            repository.close();
            repository = null;
        }

        super.onDestroy();
    }
}
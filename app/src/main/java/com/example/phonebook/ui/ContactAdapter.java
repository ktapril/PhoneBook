package com.example.phonebook.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.phonebook.R;
import com.example.phonebook.model.Contact;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ContactAdapter extends RecyclerView.Adapter<ContactAdapter.ContactViewHolder> {

    public interface OnContactClickListener {
        void onContactClick(Contact contact);
        void onContactLongClick(Contact contact);
        void onFavoriteClick(Contact contact);
    }

    private final List<Contact> contacts = new ArrayList<>();
    private final OnContactClickListener listener;
    private final Set<Long> selectedIds = new HashSet<>();

    private boolean selectionMode = false;

    public ContactAdapter(OnContactClickListener listener) {
        this.listener = listener;
    }

    public void setContacts(List<Contact> newContacts) {
        contacts.clear();

        if (newContacts != null) {
            contacts.addAll(newContacts);
        }

        notifyDataSetChanged();
    }

    public void setSelectionMode(boolean enabled) {
        selectionMode = enabled;

        if (!enabled) {
            selectedIds.clear();
        }

        notifyDataSetChanged();
    }

    public void setSelectedIds(Set<Long> ids) {
        selectedIds.clear();

        if (ids != null) {
            selectedIds.addAll(ids);
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ContactViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_contact, parent, false);

        return new ContactViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ContactViewHolder holder,
            int position
    ) {
        Contact contact = contacts.get(position);
        boolean selected = selectedIds.contains(contact.getId());

        holder.name.setText(contact.getName());
        holder.phone.setText(formatPhone(contact.getPhone()));
        holder.initials.setText(getInitials(contact.getName()));

        holder.favorite.setText(contact.isFavorite()
                ? R.string.star_on
                : R.string.star_off);

        holder.favorite.setTextColor(
                holder.itemView.getContext().getColor(
                        contact.isFavorite() ? R.color.pink : R.color.star_off
                )
        );

        holder.selectionIndicator.setVisibility(
                selectionMode ? View.VISIBLE : View.GONE
        );

        if (selected) {
            holder.selectionIndicator.setBackgroundResource(
                    R.drawable.bg_selection_checked
            );
            holder.selectionIndicator.setText("✓");
        } else {
            holder.selectionIndicator.setBackgroundResource(
                    R.drawable.bg_selection_unchecked
            );
            holder.selectionIndicator.setText("");
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onContactClick(contact);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            if (listener != null) {
                listener.onContactLongClick(contact);
            }

            return true;
        });

        holder.favorite.setEnabled(!selectionMode);
        holder.favorite.setAlpha(selectionMode ? 0.4f : 1f);

        holder.favorite.setOnClickListener(v -> {
            if (!selectionMode && listener != null) {
                listener.onFavoriteClick(contact);
            }
        });
    }

    private String formatPhone(String phone) {
        return PhoneNumbers.formatInternational(phone);
    }

    private String getInitials(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "?";
        }

        String[] parts = name.trim().split("\\s+");

        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase(Locale.ROOT);
        }

        return (
                parts[0].substring(0, 1)
                        + parts[1].substring(0, 1)
        ).toUpperCase(Locale.ROOT);
    }

    @Override
    public int getItemCount() {
        return contacts.size();
    }

    static class ContactViewHolder extends RecyclerView.ViewHolder {

        final TextView initials;
        final TextView name;
        final TextView phone;
        final TextView favorite;
        final TextView selectionIndicator;

        ContactViewHolder(@NonNull View itemView) {
            super(itemView);

            initials = itemView.findViewById(R.id.text_avatar_initials);
            name = itemView.findViewById(R.id.text_contact_name);
            phone = itemView.findViewById(R.id.text_contact_phone);
            favorite = itemView.findViewById(R.id.button_favorite);
            selectionIndicator = itemView.findViewById(
                    R.id.text_selection_indicator
            );
        }
    }
}
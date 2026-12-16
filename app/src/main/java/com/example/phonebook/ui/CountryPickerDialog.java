package com.example.phonebook.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import com.example.phonebook.R;
import com.example.phonebook.model.Country;

import java.util.ArrayList;
import java.util.List;

public final class CountryPickerDialog {

    public interface OnCountrySelected {
        void onCountrySelected(Country country);
    }

    private final Context context;

    public CountryPickerDialog(Context context) {
        this.context = context;
    }

    public void show(final OnCountrySelected callback) {
        final Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(
                R.layout.pi_dialog_country_picker,
                null,
                false
        );

        dialog.setContentView(view);

        Window window = dialog.getWindow();

        if (window != null) {
            window.setBackgroundDrawable(
                    new ColorDrawable(Color.TRANSPARENT)
            );
        }

        final List<Country> shown = new ArrayList<>(Country.all());

        ListView list = view.findViewById(R.id.pi_country_list);
        CountryAdapter adapter = new CountryAdapter(shown);
        list.setAdapter(adapter);

        list.setOnItemClickListener((parent, row, position, id) -> {
            if (callback != null) {
                callback.onCountrySelected(adapter.getItem(position));
            }
            dialog.dismiss();
        });

        EditText search = view.findViewById(R.id.pi_country_search);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {
                adapter.filter(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        dialog.show();

        window = dialog.getWindow();

        if (window != null) {
            DisplayMetrics dm = context.getResources().getDisplayMetrics();

            int width = dm.widthPixels - (int) (32 * dm.density);
            int height = (int) (dm.heightPixels * 0.62f);

            window.setLayout(
                    width,
                    height
            );
            window.setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            );
        }
    }

    private final class CountryAdapter extends BaseAdapter {

        private final List<Country> items;
        private final List<Country> allItems;

        CountryAdapter(List<Country> initialItems) {
            this.items = initialItems;
            this.allItems = new ArrayList<>(initialItems);
        }

        void filter(String query) {
            items.clear();

            for (Country country : allItems) {
                if (country.matches(query)) {
                    items.add(country);
                }
            }

            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Country getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(
                int position,
                View convertView,
                ViewGroup parent) {

            View row = convertView != null
                    ? convertView
                    : LayoutInflater.from(context).inflate(
                            R.layout.pi_item_country,
                            parent,
                            false
                    );

            Country country = getItem(position);

            ((TextView) row.findViewById(R.id.pi_country_flag))
                    .setText(country.getFlag());

            ((TextView) row.findViewById(R.id.pi_country_name))
                    .setText(country.getDisplayName());

            ((TextView) row.findViewById(R.id.pi_country_code))
                    .setText("+" + country.getCallingCode());

            return row;
        }
    }
}
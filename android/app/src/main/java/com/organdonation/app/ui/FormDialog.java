package com.organdonation.app.ui;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.organdonation.app.R;
import com.organdonation.app.util.Ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds a simple form inside an AlertDialog, so small forms need no separate layout file.
 * The dialog stays open when validation fails, so the user keeps what they typed.
 */
public final class FormDialog {

    public interface Listener {
        /** Returns an error message to keep the dialog open, or null to accept the values. */
        String validate(Map<String, String> values);

        void onSubmit(Map<String, String> values);
    }

    /** One input. Either a text field (options == null) or a spinner with fixed choices. */
    public static final class Field {
        final String key;
        final String label;
        final String initial;
        final String hint;
        final String[] options;
        final int inputType;

        private Field(String key, String label, String initial, String hint, String[] options, int inputType) {
            this.key = key;
            this.label = label;
            this.initial = initial;
            this.hint = hint;
            this.options = options;
            this.inputType = inputType;
        }

        public static Field text(String key, String label, String initial) {
            return new Field(key, label, initial, null, null, InputType.TYPE_CLASS_TEXT);
        }

        public static Field hinted(String key, String label, String initial, String hint) {
            return new Field(key, label, initial, hint, null, InputType.TYPE_CLASS_TEXT);
        }

        public static Field multiline(String key, String label, String initial) {
            return new Field(key, label, initial, null, null,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        }

        public static Field password(String key, String label) {
            return new Field(key, label, null, null, null,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }

        public static Field phone(String key, String label, String initial) {
            return new Field(key, label, initial, null, null, InputType.TYPE_CLASS_PHONE);
        }

        public static Field number(String key, String label, String initial) {
            return new Field(key, label, initial, null, null, InputType.TYPE_CLASS_NUMBER);
        }

        public static Field choice(String key, String label, String[] options, String initial) {
            return new Field(key, label, initial, null, options, InputType.TYPE_CLASS_TEXT);
        }
    }

    private FormDialog() {
    }

    public static void show(Context context, String title, String positiveText, List<Field> fields,
                            Listener listener) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (context.getResources().getDisplayMetrics().density * 20);
        layout.setPadding(pad, pad / 2, pad, 0);

        final Map<String, View> inputs = new LinkedHashMap<>();
        for (Field field : fields) {
            TextView label = new TextView(context);
            label.setText(field.label);
            label.setPadding(0, pad / 2, 0, 0);
            layout.addView(label);

            if (field.options != null) {
                Spinner spinner = new Spinner(context);
                ArrayAdapter<String> adapter = new ArrayAdapter<>(context,
                        android.R.layout.simple_spinner_item, field.options);
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinner.setAdapter(adapter);
                int index = indexOf(field.options, field.initial);
                if (index >= 0) {
                    spinner.setSelection(index);
                }
                layout.addView(spinner);
                inputs.put(field.key, spinner);
            } else {
                EditText edit = new EditText(context);
                edit.setInputType(field.inputType);
                if (field.initial != null) {
                    edit.setText(field.initial);
                }
                if (field.hint != null) {
                    edit.setHint(field.hint);
                }
                layout.addView(edit);
                inputs.put(field.key, edit);
            }
        }

        final AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(title)
                .setView(layout)
                .setPositiveButton(positiveText, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        dialog.show();

        Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        positive.setOnClickListener(v -> {
            Map<String, String> values = read(inputs);
            String error = listener.validate(values);
            if (error != null) {
                Ui.toast(context, error);
                return;
            }
            dialog.dismiss();
            listener.onSubmit(values);
        });
    }

    private static Map<String, String> read(Map<String, View> inputs) {
        Map<String, String> values = new LinkedHashMap<>();
        for (Map.Entry<String, View> entry : inputs.entrySet()) {
            View view = entry.getValue();
            if (view instanceof Spinner) {
                Object selected = ((Spinner) view).getSelectedItem();
                values.put(entry.getKey(), selected == null ? "" : selected.toString());
            } else {
                values.put(entry.getKey(), Ui.text((EditText) view));
            }
        }
        return values;
    }

    private static int indexOf(String[] options, String value) {
        if (value == null) {
            return -1;
        }
        List<String> list = new ArrayList<>();
        for (String option : options) {
            list.add(option);
        }
        return list.indexOf(value);
    }
}

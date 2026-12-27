package org.marelias.contacts.components;

import android.content.Context;
import android.database.DataSetObserver;
import android.util.AttributeSet;
import android.widget.ArrayAdapter;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatTextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Spinner-like control that lets the user pick more than one item.
 */
public class MultiSpinner extends AppCompatTextView {
    public interface MultiSpinnerListener {
        void onItemsSelected(boolean[] selected);
    }

    private ArrayAdapter<?> adapter;
    private boolean[] selected = new boolean[0];
    private MultiSpinnerListener listener;
    private final DataSetObserver dataSetObserver = new DataSetObserver() {
        @Override
        public void onChanged() {
            syncSelectionSize();
            refreshDisplayedText();
        }

        @Override
        public void onInvalidated() {
            syncSelectionSize();
            refreshDisplayedText();
        }
    };

    public MultiSpinner(Context context) {
        this(context, null);
    }

    public MultiSpinner(Context context, AttributeSet attrs) {
        this(context, attrs, android.R.attr.spinnerStyle);
    }

    public MultiSpinner(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> showSelectionDialog());
    }

    public void setAdapter(ArrayAdapter<?> adapter, boolean nothingSelected, MultiSpinnerListener listener) {
        if (this.adapter != null) {
            this.adapter.unregisterDataSetObserver(dataSetObserver);
        }
        this.adapter = adapter;
        this.listener = listener;
        if (this.adapter != null) {
            this.adapter.registerDataSetObserver(dataSetObserver);
        }
        selected = new boolean[itemCount()];
        if (!nothingSelected && selected.length > 0) selected[0] = true;
        refreshDisplayedText();
    }

    public boolean[] getSelected() {
        syncSelectionSize();
        return selected;
    }

    public void setSelected(boolean[] selectedItems) {
        syncSelectionSize();
        if (selectedItems == null) return;
        int length = Math.min(selected.length, selectedItems.length);
        for (int i = 0; i < length; i++) {
            selected[i] = selectedItems[i];
        }
        refreshDisplayedText();
        notifyListener();
    }

    private void showSelectionDialog() {
        if (adapter == null || adapter.getCount() == 0) return;
        syncSelectionSize();
        CharSequence[] items = new CharSequence[adapter.getCount()];
        for (int i = 0; i < adapter.getCount(); i++) {
            Object item = adapter.getItem(i);
            items[i] = item == null ? "" : item.toString();
        }
        boolean[] dialogSelection = selected.clone();
        new AlertDialog.Builder(getContext())
            .setMultiChoiceItems(items, dialogSelection, (dialog, which, isChecked) -> dialogSelection[which] = isChecked)
            .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                selected = dialogSelection;
                refreshDisplayedText();
                notifyListener();
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    private void syncSelectionSize() {
        int count = itemCount();
        if (selected.length == count) return;
        boolean[] resized = new boolean[count];
        int copyLength = Math.min(selected.length, count);
        System.arraycopy(selected, 0, resized, 0, copyLength);
        selected = resized;
    }

    private int itemCount() {
        return adapter == null ? 0 : adapter.getCount();
    }

    private void refreshDisplayedText() {
        if (adapter == null) {
            setText("");
            return;
        }
        List<String> selectedLabels = new ArrayList<>();
        for (int i = 0; i < adapter.getCount() && i < selected.length; i++) {
            if (!selected[i]) continue;
            Object item = adapter.getItem(i);
            selectedLabels.add(item == null ? "" : item.toString());
        }
        if (selectedLabels.isEmpty()) {
            setText("");
        } else {
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < selectedLabels.size(); i++) {
                if (i > 0) builder.append(", ");
                builder.append(selectedLabels.get(i));
            }
            setText(builder.toString());
        }
    }

    private void notifyListener() {
        if (listener != null) listener.onItemsSelected(selected);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (adapter != null) {
            try {
                adapter.registerDataSetObserver(dataSetObserver);
            } catch (IllegalStateException ignored) {
                // Observer is already registered.
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (adapter != null) {
            try {
                adapter.unregisterDataSetObserver(dataSetObserver);
            } catch (IllegalStateException ignored) {
                // Observer was already unregistered.
            }
        }
        super.onDetachedFromWindow();
    }
}

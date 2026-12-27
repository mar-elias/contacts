package org.marelias.contacts.utils;


import static org.marelias.contacts.components.TintedDrawablesStore.getTintedDrawable;
import static org.marelias.contacts.utils.PrimitiveDataTypeUtils.toPrimitiveBools;

import android.content.Context;
import android.widget.ArrayAdapter;

import org.marelias.contacts.R;
import org.marelias.contacts.components.EditSpinner;
import org.marelias.contacts.components.MultiSpinner;

import java.util.List;

public class SpinnerUtil {
    public static <T> void setSelection(List<T> itemsToSelect, List<T> allItems, MultiSpinner multiSpinner) {
        boolean[] selectionMatrix = toPrimitiveBools(Common.map(allItems, itemsToSelect::contains));
        multiSpinner.setSelected(selectionMatrix);
    }

    public static <T> List<T> getSelectedItems(MultiSpinner spinner, List<T> allItems) {
        boolean[] selectionMatrix = spinner.getSelected();
        return Common.filterIndexed(allItems, (index, item) -> index < selectionMatrix.length && selectionMatrix[index]);
    }

    public static void setItem(String text, List<String> items, EditSpinner editSpinner) {
        int indexOfType = items.indexOf(text);
        if (indexOfType == -1) editSpinner.setText(text);
        else editSpinner.selectItem(indexOfType);
    }

    public static void setupSpinner(List<String> items, EditSpinner spinner, Context context) {
        spinner.setDropDownDrawable(getTintedDrawable(R.drawable.ic_arrow_drop_down_black_24dp, context));
        spinner.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, items));
        if (items.size() > 0) spinner.selectItem(0);
    }
}

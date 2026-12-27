package org.marelias.contacts.components.fieldcollections.textinputspinnerfieldcollection;


import static org.marelias.contacts.utils.Common.mapIndexes;

import android.animation.LayoutTransition;
import android.content.Context;
import android.content.res.TypedArray;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;

import java.util.List;

import org.marelias.contacts.R;
import org.marelias.contacts.components.fieldcollections.InputFieldCollection;
import org.marelias.contacts.utils.Common;

public class TextInputAndSpinnerFieldCollection extends InputFieldCollection<TextInputAndSpinnerViewHolder> {
    private static final int REORDER_LAYOUT_TRANSITION_MS = 220;
    private static final float DISABLED_BUTTON_ALPHA = 0.35f;

    public List<String> fieldTypes;
    public String hint;
    public int inputType;
    private boolean reorderable;

    public TextInputAndSpinnerFieldCollection(Context context) {
        this(context, null);
    }

    public TextInputAndSpinnerFieldCollection(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public TextInputAndSpinnerFieldCollection(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        processAttributesPassedThroughXML(context, attrs);
        if (reorderable) {
            setupReorderButtons();
        }
    }

    protected void processAttributesPassedThroughXML(Context context, @Nullable AttributeSet attrs) {
        TypedArray typedArray = context.obtainStyledAttributes(attrs, R.styleable.InputFieldCollection);
        CharSequence[] fieldTypesArray = typedArray.getTextArray(R.styleable.InputFieldCollection_android_entries);
        if (fieldTypesArray != null)
            fieldTypes = Common.mapIndexes(fieldTypesArray.length, index -> fieldTypesArray[index].toString());
        hint = typedArray.getString(R.styleable.InputFieldCollection_android_hint);
        inputType = typedArray.getInt(R.styleable.InputFieldCollection_android_inputType, 0);
        reorderable = typedArray.getBoolean(R.styleable.InputFieldCollection_reorderable, false);
        typedArray.recycle();
    }

    private void setupReorderButtons() {
        LayoutTransition reorderLayoutTransition = new LayoutTransition();
        reorderLayoutTransition.enableTransitionType(LayoutTransition.APPEARING);
        reorderLayoutTransition.enableTransitionType(LayoutTransition.DISAPPEARING);
        reorderLayoutTransition.enableTransitionType(LayoutTransition.CHANGING);
        reorderLayoutTransition.setDuration(REORDER_LAYOUT_TRANSITION_MS);
        reorderLayoutTransition.setAnimateParentHierarchy(false);
        fieldsHolderLayout.setLayoutTransition(reorderLayoutTransition);
    }

    @Override
    public TextInputAndSpinnerViewHolder addOneMoreView() {
        TextInputAndSpinnerViewHolder holder = super.addOneMoreView();
        if (reorderable) {
            attachReorderButtons(holder);
            updateReorderButtonStates();
        }
        return holder;
    }

    @Override
    public TextInputAndSpinnerViewHolder createNewField() {
        int layoutId = reorderable ? R.layout.layout_edit_field_and_type_reorderable : R.layout.layout_edit_field_and_type;
        View inflatedView = layoutInflater.inflate(layoutId, fieldsHolderLayout, false);
        return new TextInputAndSpinnerViewHolder(hint, inputType, fieldTypes, inflatedView, getContext());
    }

    private void attachReorderButtons(TextInputAndSpinnerViewHolder holder) {
        View moveUpButton = holder.getView().findViewById(R.id.reorder_move_up);
        View moveDownButton = holder.getView().findViewById(R.id.reorder_move_down);
        if (moveUpButton != null) {
            moveUpButton.setOnClickListener(v -> moveFieldBy(holder, -1));
        }
        if (moveDownButton != null) {
            moveDownButton.setOnClickListener(v -> moveFieldBy(holder, 1));
        }
    }

    private void moveFieldBy(TextInputAndSpinnerViewHolder holder, int offset) {
        int fromIndex = fieldViewHoldersList.indexOf(holder);
        if (fromIndex < 0) return;
        moveFieldToIndex(fromIndex, fromIndex + offset);
    }

    @Override
    protected void onFieldOrderChanged() {
        updateReorderButtonStates();
    }

    private void updateReorderButtonStates() {
        int lastIndex = fieldViewHoldersList.size() - 1;
        for (int i = 0; i < fieldViewHoldersList.size(); i++) {
            View row = fieldViewHoldersList.get(i).getView();
            setReorderButtonEnabled(row.findViewById(R.id.reorder_move_up), i > 0);
            setReorderButtonEnabled(row.findViewById(R.id.reorder_move_down), i < lastIndex);
        }
    }

    private void setReorderButtonEnabled(@Nullable View button, boolean enabled) {
        if (button == null) return;
        button.setEnabled(enabled);
        button.setClickable(enabled);
        button.setAlpha(enabled ? 1f : DISABLED_BUTTON_ALPHA);
    }

    public List<Pair<String, String>> getValuesAndTypes() {
        int childCount = fieldViewHoldersList.size();
        if (childCount == 0) return null;
        return Common.reject(
            mapIndexes(childCount, index -> fieldViewHoldersList.get(index).getValueAndTypeAsPair()),
            valueAndTypePair -> TextUtils.isEmpty(valueAndTypePair.first)
        );
    }

    public void set(String hint, int inputType, List<String> fieldTypes) {
        this.hint = hint;
        this.inputType = inputType;
        this.fieldTypes = fieldTypes;
    }

    public void setFieldTypes(List<String> fieldTypes) {
        this.fieldTypes = fieldTypes;
    }

    public void addOneMoreView(String value, String type) {
        addOneMoreView().set(value, type);
    }
}

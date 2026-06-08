package org.marelias.contacts.components.fieldcollections.textinputspinnerfieldcollection;


import static org.marelias.contacts.utils.Common.mapIndexes;

import android.animation.LayoutTransition;
import android.content.ClipData;
import android.content.Context;
import android.content.res.TypedArray;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.DragEvent;
import android.view.MotionEvent;
import android.view.View;

import com.github.underscore.U;

import java.util.List;

import org.marelias.contacts.R;
import org.marelias.contacts.components.fieldcollections.InputFieldCollection;
import org.marelias.contacts.utils.Common;

public class TextInputAndSpinnerFieldCollection extends InputFieldCollection<TextInputAndSpinnerViewHolder> {
    private static final int REORDER_LAYOUT_TRANSITION_MS = 220;

    public List<String> fieldTypes;
    public String hint;
    public int inputType;
    private boolean reorderable;
    @Nullable
    private TextInputAndSpinnerViewHolder draggingHolder;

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
            setupDragAndDrop();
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

    private void setupDragAndDrop() {
        LayoutTransition transition = new LayoutTransition();
        transition.enableTransitionType(LayoutTransition.APPEARING);
        transition.enableTransitionType(LayoutTransition.DISAPPEARING);
        transition.enableTransitionType(LayoutTransition.CHANGING);
        transition.setDuration(REORDER_LAYOUT_TRANSITION_MS);
        transition.setAnimateParentHierarchy(false);
        fieldsHolderLayout.setLayoutTransition(transition);

        fieldsHolderLayout.setOnDragListener((v, event) -> {
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    if (event.getLocalState() instanceof TextInputAndSpinnerViewHolder) {
                        draggingHolder = (TextInputAndSpinnerViewHolder) event.getLocalState();
                        draggingHolder.getView().setAlpha(0.4f);
                        return true;
                    }
                    return false;
                case DragEvent.ACTION_DRAG_LOCATION:
                    if (!(event.getLocalState() instanceof TextInputAndSpinnerViewHolder)) return true;
                    TextInputAndSpinnerViewHolder dragged = (TextInputAndSpinnerViewHolder) event.getLocalState();
                    int from = fieldViewHoldersList.indexOf(dragged);
                    if (from < 0) return true;
                    int to = getDropIndexForY(event.getY());
                    if (from != to) {
                        moveFieldToIndex(from, to);
                    }
                    return true;
                case DragEvent.ACTION_DRAG_ENTERED:
                case DragEvent.ACTION_DRAG_EXITED:
                    return true;
                case DragEvent.ACTION_DROP:
                    if (!(event.getLocalState() instanceof TextInputAndSpinnerViewHolder)) {
                        return false;
                    }
                    TextInputAndSpinnerViewHolder dropped = (TextInputAndSpinnerViewHolder) event.getLocalState();
                    int dropFrom = fieldViewHoldersList.indexOf(dropped);
                    if (dropFrom < 0) return false;
                    int dropTo = getDropIndexForY(event.getY());
                    if (dropFrom != dropTo) {
                        moveFieldToIndex(dropFrom, dropTo);
                    }
                    return true;
                case DragEvent.ACTION_DRAG_ENDED:
                    if (draggingHolder != null) {
                        draggingHolder.getView().setAlpha(1f);
                        draggingHolder = null;
                    }
                    return true;
                default:
                    return false;
            }
        });
    }

    private int getDropIndexForY(float y) {
        int count = fieldsHolderLayout.getChildCount();
        if (count == 0) return 0;
        for (int i = 0; i < count; i++) {
            View child = fieldsHolderLayout.getChildAt(i);
            float mid = (child.getTop() + child.getBottom()) / 2f;
            if (y < mid) return i;
        }
        return count - 1;
    }

    @Override
    public TextInputAndSpinnerViewHolder addOneMoreView() {
        TextInputAndSpinnerViewHolder holder = super.addOneMoreView();
        if (reorderable) {
            attachDragHandle(holder);
        }
        return holder;
    }

    @Override
    public TextInputAndSpinnerViewHolder createNewField() {
        int layoutId = reorderable ? R.layout.layout_edit_field_and_type_reorderable : R.layout.layout_edit_field_and_type;
        View inflatedView = layoutInflater.inflate(layoutId, fieldsHolderLayout, false);
        return new TextInputAndSpinnerViewHolder(hint, inputType, fieldTypes, inflatedView, getContext());
    }

    private void attachDragHandle(TextInputAndSpinnerViewHolder holder) {
        View handle = holder.getView().findViewById(R.id.reorder_drag_handle);
        if (handle == null) return;
        handle.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
                View row = holder.getView();
                ClipData clip = ClipData.newPlainText("", "");
                View.DragShadowBuilder shadow = new View.DragShadowBuilder(row);
                row.startDragAndDrop(clip, shadow, holder, 0);
                return true;
            }
            return false;
        });
    }

    public List<Pair<String, String>> getValuesAndTypes() {
        int childCount = fieldViewHoldersList.size();
        if (childCount == 0) return null;
        return U.chain(mapIndexes(childCount, index -> fieldViewHoldersList.get(index).getValueAndTypeAsPair()))
            .reject(valueAndTypePair -> TextUtils.isEmpty(valueAndTypePair.first))
            .value();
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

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
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.ScrollView;

import com.github.underscore.U;

import java.util.List;

import org.marelias.contacts.R;
import org.marelias.contacts.components.fieldcollections.InputFieldCollection;
import org.marelias.contacts.utils.Common;

public class TextInputAndSpinnerFieldCollection extends InputFieldCollection<TextInputAndSpinnerViewHolder> {
    private static final int REORDER_LAYOUT_TRANSITION_MS = 220;
    private static final int AUTO_SCROLL_EDGE_DP = 56;
    private static final int AUTO_SCROLL_STEP_DP = 18;

    public List<String> fieldTypes;
    public String hint;
    public int inputType;
    private boolean reorderable;
    @Nullable
    private TextInputAndSpinnerViewHolder draggingHolder;
    @Nullable
    private LayoutTransition reorderLayoutTransition;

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
        reorderLayoutTransition = new LayoutTransition();
        reorderLayoutTransition.enableTransitionType(LayoutTransition.APPEARING);
        reorderLayoutTransition.enableTransitionType(LayoutTransition.DISAPPEARING);
        reorderLayoutTransition.enableTransitionType(LayoutTransition.CHANGING);
        reorderLayoutTransition.setDuration(REORDER_LAYOUT_TRANSITION_MS);
        reorderLayoutTransition.setAnimateParentHierarchy(false);
        fieldsHolderLayout.setLayoutTransition(reorderLayoutTransition);

        fieldsHolderLayout.setOnDragListener((v, event) -> handleReorderDrag(event));
    }

    private boolean handleReorderDrag(DragEvent event) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                if (event.getLocalState() instanceof TextInputAndSpinnerViewHolder) {
                    draggingHolder = (TextInputAndSpinnerViewHolder) event.getLocalState();
                    draggingHolder.getView().setAlpha(0.4f);
                    fieldsHolderLayout.setLayoutTransition(null);
                    return true;
                }
                return false;
            case DragEvent.ACTION_DRAG_LOCATION:
                if (draggingHolder == null) return true;
                autoScrollParentIfNeeded(event.getY());
                moveDraggedFieldToward(event.getY());
                return true;
            case DragEvent.ACTION_DRAG_ENTERED:
            case DragEvent.ACTION_DRAG_EXITED:
                return true;
            case DragEvent.ACTION_DROP:
                if (draggingHolder == null) return false;
                moveDraggedFieldToward(event.getY());
                return true;
            case DragEvent.ACTION_DRAG_ENDED:
                if (draggingHolder != null) {
                    draggingHolder.getView().setAlpha(1f);
                    draggingHolder = null;
                }
                fieldsHolderLayout.setLayoutTransition(reorderLayoutTransition);
                return true;
            default:
                return false;
        }
    }

    /**
     * Moves the dragged row one neighbor at a time. Using an absolute drop index
     * makes the row jump under the finger and then immediately jump back.
     */
    private void moveDraggedFieldToward(float y) {
        if (draggingHolder == null) return;
        int from = fieldViewHoldersList.indexOf(draggingHolder);
        if (from < 0) return;

        while (from > 0) {
            View above = fieldsHolderLayout.getChildAt(from - 1);
            float aboveMid = (above.getTop() + above.getBottom()) / 2f;
            if (y >= aboveMid) break;
            moveFieldToIndex(from, from - 1);
            from--;
        }

        int lastIndex = fieldsHolderLayout.getChildCount() - 1;
        while (from < lastIndex) {
            View below = fieldsHolderLayout.getChildAt(from + 1);
            float belowMid = (below.getTop() + below.getBottom()) / 2f;
            if (y <= belowMid) break;
            moveFieldToIndex(from, from + 1);
            from++;
        }
    }

    private void autoScrollParentIfNeeded(float yInHolder) {
        ScrollView scrollView = findParentScrollView();
        if (scrollView == null) return;

        int[] holderLocation = new int[2];
        int[] scrollLocation = new int[2];
        fieldsHolderLayout.getLocationOnScreen(holderLocation);
        scrollView.getLocationOnScreen(scrollLocation);

        float density = getResources().getDisplayMetrics().density;
        int edge = Math.round(AUTO_SCROLL_EDGE_DP * density);
        int step = Math.round(AUTO_SCROLL_STEP_DP * density);
        float fingerYOnScreen = holderLocation[1] + yInHolder;

        if (fingerYOnScreen < scrollLocation[1] + edge) {
            scrollView.scrollBy(0, -step);
        } else if (fingerYOnScreen > scrollLocation[1] + scrollView.getHeight() - edge) {
            scrollView.scrollBy(0, step);
        }
    }

    @Nullable
    private ScrollView findParentScrollView() {
        ViewParent parent = getParent();
        while (parent != null) {
            if (parent instanceof ScrollView) return (ScrollView) parent;
            parent = parent.getParent();
        }
        return null;
    }

    @Override
    public TextInputAndSpinnerViewHolder addOneMoreView() {
        TextInputAndSpinnerViewHolder holder = super.addOneMoreView();
        if (reorderable) {
            attachDragHandle(holder);
            disableDropTargets(holder.getView());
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
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                disallowParentIntercept(v);
                View row = holder.getView();
                ClipData clip = ClipData.newPlainText("", "");
                View.DragShadowBuilder shadow = new View.DragShadowBuilder(row);
                row.startDragAndDrop(clip, shadow, holder, 0);
                return true;
            }
            return action == MotionEvent.ACTION_MOVE
                || action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_CANCEL;
        });
    }

    private void disallowParentIntercept(View view) {
        ViewParent parent = view.getParent();
        while (parent != null) {
            parent.requestDisallowInterceptTouchEvent(true);
            parent = parent.getParent();
        }
    }

    /**
     * Editable TextViews accept drags by default, so phone fields would steal the
     * reorder gesture and could receive the empty drop payload.
     */
    private void disableDropTargets(View view) {
        view.setOnDragListener((v, event) -> false);
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            disableDropTargets(group.getChildAt(i));
        }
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

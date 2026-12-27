package org.marelias.contacts.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.Editable;
import android.text.Selection;
import android.text.method.KeyListener;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ListAdapter;
import android.widget.ListPopupWindow;

import androidx.appcompat.widget.AppCompatEditText;

import org.marelias.contacts.R;

/**
 * Editable text field with a dropdown of preset values.
 */
public class EditSpinner extends AppCompatEditText {
    private static final long POPUP_REOPEN_DELAY_MS = 200L;

    private ListPopupWindow popup;
    private ListAdapter adapter;
    private Drawable dropDownDrawable;
    private boolean editable = true;
    private KeyListener keyListener;
    private boolean dropDownTouchedDown;
    private long lastDismissTime;

    public EditSpinner(Context context) {
        this(context, null);
    }

    public EditSpinner(Context context, AttributeSet attrs) {
        this(context, attrs, androidx.appcompat.R.attr.editTextStyle);
    }

    public EditSpinner(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context, attrs, defStyleAttr);
    }

    private void init(Context context, AttributeSet attrs, int defStyleAttr) {
        popup = new ListPopupWindow(context, attrs);
        popup.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        popup.setPromptPosition(ListPopupWindow.POSITION_PROMPT_BELOW);
        popup.setWidth(ViewGroup.LayoutParams.WRAP_CONTENT);
        popup.setHeight(ViewGroup.LayoutParams.WRAP_CONTENT);
        popup.setAnchorView(this);
        popup.setOnItemClickListener(this::onDropDownItemClicked);
        popup.setOnDismissListener(() -> lastDismissTime = SystemClock.elapsedRealtime());

        TypedArray typedArray = context.obtainStyledAttributes(attrs, R.styleable.EditSpinner, defStyleAttr, 0);
        Drawable drawable = typedArray.getDrawable(R.styleable.EditSpinner_dropDownDrawable);
        typedArray.recycle();
        if (drawable != null) setDropDownDrawable(drawable);

        keyListener = getKeyListener();
        editable = keyListener != null;
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public void setAdapter(ListAdapter adapter) {
        this.adapter = adapter;
        popup.setAdapter(adapter);
    }

    public void selectItem(int index) {
        if (adapter == null || index < 0 || index >= adapter.getCount()) return;
        Object item = adapter.getItem(index);
        if (item == null) return;
        replaceText(item.toString());
    }

    public int getListSelection() {
        if (adapter == null) return -1;
        String currentText = getText() == null ? "" : getText().toString();
        for (int i = 0; i < adapter.getCount(); i++) {
            Object item = adapter.getItem(i);
            if (item != null && currentText.equals(item.toString())) return i;
        }
        return -1;
    }

    public void setEditable(boolean isEditable) {
        if (editable == isEditable) return;
        editable = isEditable;
        if (isEditable) {
            if (keyListener != null) setKeyListener(keyListener);
        } else {
            keyListener = getKeyListener();
            setKeyListener(null);
        }
    }

    public void setDropDownDrawable(Drawable drawable) {
        dropDownDrawable = drawable;
        if (drawable != null) {
            setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, drawable, null);
        }
    }

    public void showDropDown() {
        if (popup.getAnchorView() == null) popup.setAnchorView(this);
        if (!popup.isShowing()) {
            popup.setInputMethodMode(ListPopupWindow.INPUT_METHOD_NEEDED);
        }
        requestFocus();
        popup.show();
        if (popup.getListView() != null) {
            popup.getListView().setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        }
    }

    public void dismissDropDown() {
        popup.dismiss();
    }

    private void onDropDownItemClicked(AdapterView<?> parent, View view, int position, long id) {
        if (adapter != null && position >= 0 && position < adapter.getCount()) {
            Object item = adapter.getItem(position);
            if (item != null) replaceText(item.toString());
        }
        dismissDropDown();
    }

    private void replaceText(CharSequence text) {
        setText(text);
        Editable spannable = getText();
        if (spannable != null) Selection.setSelection(spannable, spannable.length());
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
        if (!focused) dismissDropDown();
    }

    @Override
    protected void onDetachedFromWindow() {
        dismissDropDown();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                dropDownTouchedDown = isInDropDownClickArea(event);
                if (dropDownTouchedDown) return true;
                break;
            case MotionEvent.ACTION_UP:
                if (dropDownTouchedDown && isInDropDownClickArea(event)) {
                    if (SystemClock.elapsedRealtime() - lastDismissTime > POPUP_REOPEN_DELAY_MS) {
                        clearFocus();
                        showDropDown();
                    } else {
                        dismissDropDown();
                    }
                    return true;
                }
                break;
        }
        return super.onTouchEvent(event);
    }

    private boolean isInDropDownClickArea(MotionEvent event) {
        int areaLeft = editable ? getWidth() - getCompoundPaddingRight() : 0;
        return event.getX() > areaLeft
            && event.getX() < getWidth()
            && event.getY() > 0
            && event.getY() < getHeight();
    }

    @Override
    public void setCompoundDrawables(Drawable left, Drawable top, Drawable right, Drawable bottom) {
        super.setCompoundDrawables(left, top, dropDownDrawable != null ? dropDownDrawable : right, bottom);
    }
}

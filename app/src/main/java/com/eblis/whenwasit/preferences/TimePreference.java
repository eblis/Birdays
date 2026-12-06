/*
 * Copyright 2017 Evgeny Timofeev
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.eblis.whenwasit.preferences;

import android.content.Context;
import android.content.res.TypedArray;
import android.preference.DialogPreference;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TimePicker;

import com.eblis.whenwasit.R;
import com.eblis.whenwasit.utils.NotificationTime;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Picks the notification time of day. The value is persisted as minutes after midnight (see {@link NotificationTime}).
 */
public class TimePreference extends DialogPreference {

    private int minutes = NotificationTime.DEFAULT_MINUTES;
    private TimePicker picker = null;

    public TimePreference(Context context) {
        this(context, null);
    }

    public TimePreference(Context context, AttributeSet attrs) {
        this(context, attrs, android.R.attr.dialogPreferenceStyle);
    }

    public TimePreference(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setPositiveButtonText(R.string.ok_button);
        setNegativeButtonText(R.string.cancel_button);
    }

    @Override
    protected View onCreateDialogView() {
        picker = new TimePicker(getContext());
        picker.setIs24HourView(DateFormat.is24HourFormat(getContext()));
        return (picker);
    }

    @Override
    protected void onBindDialogView(View v) {
        super.onBindDialogView(v);
        picker.setHour(NotificationTime.hour(minutes));
        picker.setMinute(NotificationTime.minute(minutes));
    }

    @Override
    protected void onDialogClosed(boolean positiveResult) {
        super.onDialogClosed(positiveResult);
        if (positiveResult) {
            final long newValue = picker.getHour() * 60L + picker.getMinute();
            if (callChangeListener(newValue)) {
                minutes = (int) newValue;
                persistLong(newValue);
                setSummary(getSummary());
                notifyChanged();
            }
        }
    }

    @Override
    protected Object onGetDefaultValue(TypedArray a, int index) {
        return (a.getString(index));
    }

    @Override
    protected void onSetInitialValue(boolean restoreValue, Object defaultValue) {
        if (restoreValue && getSharedPreferences() != null) {
            minutes = NotificationTime.get(getSharedPreferences());
        } else {
            minutes = NotificationTime.DEFAULT_MINUTES;
            if (defaultValue != null) {
                try {
                    minutes = NotificationTime.fromStoredValue(Long.parseLong((String) defaultValue), TimeZone.getDefault());
                } catch (NumberFormatException ignored) {
                    // keep the built-in default
                }
            }
            persistLong(minutes);
        }
        setSummary(getSummary());
    }

    @Override
    public CharSequence getSummary() {
        final Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, NotificationTime.hour(minutes));
        calendar.set(Calendar.MINUTE, NotificationTime.minute(minutes));
        return DateFormat.getTimeFormat(getContext()).format(calendar.getTime());
    }
}

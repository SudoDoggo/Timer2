package com.example.timer;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.widget.TimePicker;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int TIMER_SECONDS = 5;
    private static final long RING_DURATION_MS = 3000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoDismissTimer = this::autoDismissTimer;
    private final Runnable autoDismissAlarm = this::autoDismissAlarm;

    private TimePicker timePicker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        timePicker = findViewById(R.id.timePicker);
        timePicker.setIs24HourView(false);

        findViewById(R.id.button1).setOnClickListener(v -> setTimer());
        findViewById(R.id.button3).setOnClickListener(v -> showTimers());
        findViewById(R.id.button4).setOnClickListener(v -> silenceTimer());
        findViewById(R.id.button5).setOnClickListener(v -> setAlarm());
        findViewById(R.id.button6).setOnClickListener(v -> cancelAlarm());
        findViewById(R.id.button7).setOnClickListener(v -> showAlarms());
        findViewById(R.id.button8).setOnClickListener(v -> silenceAlarm());
    }

    @Override
    protected void onResume() {
        super.onResume();
        scheduleAutoDismiss(AlarmStore.TYPE_TIMER, autoDismissTimer);
        scheduleAutoDismiss(AlarmStore.TYPE_ALARM, autoDismissAlarm);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(autoDismissTimer);
        handler.removeCallbacks(autoDismissAlarm);
    }

    // 1) Timer'is po 5 sekundžių, laikrodžio langas nerodomas.
    private void setTimer() {
        Intent intent = new Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_MESSAGE, getString(R.string.timer_message))
                .putExtra(AlarmClock.EXTRA_LENGTH, TIMER_SECONDS)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        if (launch(intent)) {
            AlarmStore.save(this, AlarmStore.TYPE_TIMER, System.currentTimeMillis() + TIMER_SECONDS * 1000L);
            scheduleAutoDismiss(AlarmStore.TYPE_TIMER, autoDismissTimer);
            toast(getString(R.string.timer_set));
        }
    }

    // 3) Nustatytų timer'ių langas.
    private void showTimers() {
        if (!AlarmStore.exists(this, AlarmStore.TYPE_TIMER)) {
            toast(getString(R.string.no_timer));
            return;
        }
        String action = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? AlarmClock.ACTION_SHOW_TIMERS
                : AlarmClock.ACTION_SHOW_ALARMS;
        launch(new Intent(action));
    }

    // 4) Nutildyti skambantį timer'į.
    private void silenceTimer() {
        if (!AlarmStore.exists(this, AlarmStore.TYPE_TIMER)) {
            toast(getString(R.string.no_timer));
        } else if (!AlarmStore.isRinging(this, AlarmStore.TYPE_TIMER)) {
            toast(getString(R.string.timer_not_ringing));
        } else if (dismissTimer()) {
            toast(getString(R.string.timer_silenced));
        }
    }

    // 5) Žadintuvas TimePicker'yje pasirinktu laiku, laikrodžio langas nerodomas.
    private void setAlarm() {
        int hour = timePicker.getHour();
        int minute = timePicker.getMinute();
        Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_MESSAGE, getString(R.string.alarm_message))
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        if (launch(intent)) {
            long triggerAt = nextTrigger(hour, minute);
            AlarmStore.save(this, AlarmStore.TYPE_ALARM, triggerAt);
            scheduleAutoDismiss(AlarmStore.TYPE_ALARM, autoDismissAlarm);
            toast(getString(R.string.alarm_set, format(triggerAt)));
        }
    }

    // 6) Atšaukti dar neskambantį žadintuvą.
    private void cancelAlarm() {
        if (!AlarmStore.exists(this, AlarmStore.TYPE_ALARM)) {
            toast(getString(R.string.no_alarm));
        } else if (AlarmStore.isRinging(this, AlarmStore.TYPE_ALARM)) {
            toast(getString(R.string.alarm_already_ringing));
        } else if (dismissAlarm()) {
            toast(getString(R.string.alarm_cancelled));
        }
    }

    // 7) Nustatytų žadintuvų langas.
    private void showAlarms() {
        if (!AlarmStore.exists(this, AlarmStore.TYPE_ALARM)) {
            toast(getString(R.string.no_alarm));
            return;
        }
        launch(new Intent(AlarmClock.ACTION_SHOW_ALARMS));
    }

    // 8) Nutildyti skambantį žadintuvą.
    private void silenceAlarm() {
        if (!AlarmStore.exists(this, AlarmStore.TYPE_ALARM)) {
            toast(getString(R.string.no_alarm));
        } else if (!AlarmStore.isRinging(this, AlarmStore.TYPE_ALARM)) {
            toast(getString(R.string.alarm_not_ringing));
        } else if (dismissAlarm()) {
            toast(getString(R.string.alarm_silenced));
        }
    }

    private boolean dismissTimer() {
        if (launch(new Intent(AlarmClock.ACTION_DISMISS_TIMER))) {
            AlarmStore.clear(this, AlarmStore.TYPE_TIMER);
            return true;
        }
        return false;
    }
    private boolean dismissAlarm() {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(AlarmStore.get(this, AlarmStore.TYPE_ALARM));
        Intent intent = new Intent(AlarmClock.ACTION_DISMISS_ALARM)
                .putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE, AlarmClock.ALARM_SEARCH_MODE_TIME)
                .putExtra(AlarmClock.EXTRA_HOUR, calendar.get(Calendar.HOUR_OF_DAY))
                .putExtra(AlarmClock.EXTRA_MINUTES, calendar.get(Calendar.MINUTE))
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        if (launch(intent)) {
            AlarmStore.clear(this, AlarmStore.TYPE_ALARM);
            return true;
        }
        return false;
    }

    private void autoDismissTimer() {
        if (AlarmStore.exists(this, AlarmStore.TYPE_TIMER)) {
            dismissTimer();
        }
    }

    private void autoDismissAlarm() {
        if (AlarmStore.exists(this, AlarmStore.TYPE_ALARM)) {
            dismissAlarm();
        }
    }

    // Laikrodžio programa neleidžia nurodyti skambėjimo trukmės, todėl po 3 s signalą išjungiame patys.
    private void scheduleAutoDismiss(String type, Runnable task) {
        handler.removeCallbacks(task);
        if (!AlarmStore.exists(this, type)) {
            return;
        }
        long delay = AlarmStore.get(this, type) + RING_DURATION_MS - System.currentTimeMillis();
        handler.postDelayed(task, Math.max(0L, delay));
    }

    private boolean launch(Intent intent) {
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }

    private static long nextTrigger(int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_MONTH, 1);
        }
        return calendar.getTimeInMillis();
    }

    private static String format(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.US).format(new Date(millis));
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}

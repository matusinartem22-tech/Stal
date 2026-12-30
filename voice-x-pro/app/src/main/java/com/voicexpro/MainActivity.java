package com.voicexpro;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.*;
import android.media.audiofx.NoiseSuppressor;
import android.os.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread audioThread;
    private AudioManager audioManager;
    private TextView status, route, startLabel;
    private Spinner preset;
    private SeekBar strength, noise;
    private RadioGroup monitorMode;
    private CheckBox noiseReduction;
    private volatile boolean monitorProcessed = true;
    private volatile boolean noiseReductionEnabled = true;
    private volatile NoiseSuppressor activeSuppressor;
    private volatile float pitch = 1.0f, gate = 0.012f;
    private volatile int selected = 0;

    private static final int BG = Color.rgb(13, 10, 25);
    private static final int PANEL = Color.rgb(27, 20, 45);
    private static final int PANEL_ALT = Color.rgb(35, 25, 57);
    private static final int PURPLE = Color.rgb(168, 105, 255);
    private static final int PINK = Color.rgb(231, 104, 255);
    private static final int MUTED = Color.rgb(174, 163, 199);

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        audioManager = (AudioManager)getSystemService(AUDIO_SERVICE);
        getWindow().setStatusBarColor(Color.rgb(13, 10, 25));
        getWindow().setNavigationBarColor(Color.rgb(13, 10, 25));
        if (Build.VERSION.SDK_INT >= 29) getWindow().getDecorView().setSystemUiVisibility(0);
        buildUi();
        updateRoute();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        return t;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout root = vertical();
        root.setPadding(dp(20), dp(18), dp(20), dp(26));
        scroll.addView(root);
        setContentView(scroll);

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView orb = text("✦", 29, PINK);
        orb.setGravity(Gravity.CENTER);
        GradientDrawable orbBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(115, 65, 220), Color.rgb(213, 91, 235)});
        orbBg.setCornerRadius(dp(17)); orb.setBackground(orbBg);
        orb.setLayoutParams(lp(52, 52));
        brandRow.addView(orb);
        LinearLayout brandText = vertical();
        brandText.setPadding(dp(12), 0, 0, 0);
        TextView logo = text("VOICE X PRO", 23, Color.WHITE);
        logo.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        brandText.addView(logo);
        TextView sub = text("REAL-TIME VOICE STUDIO", 10, Color.rgb(196, 145, 255));
        sub.setLetterSpacing(0.13f);
        brandText.addView(sub);
        brandRow.addView(brandText, new LinearLayout.LayoutParams(0, -2, 1));
        TextView tag = text("BETA", 10, Color.WHITE);
        tag.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        tag.setPadding(dp(11), dp(7), dp(11), dp(7));
        tag.setBackground(shape(Color.rgb(77, 43, 119), Color.rgb(143, 91, 205), 30));
        brandRow.addView(tag);
        root.addView(brandRow);

        TextView hero = text("ТВОЙ ГОЛОС.\nТВОИ ПРАВИЛА.", 27, Color.WHITE);
        hero.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        hero.setLineSpacing(dp(2), 1f);
        hero.setPadding(0, dp(27), 0, dp(7));
        root.addView(hero);
        TextView intro = text("Настрой звучание и проверь обработку микрофона в реальном времени.", 13, MUTED);
        intro.setLineSpacing(dp(3), 1f);
        root.addView(intro);

        LinearLayout statusCard = vertical();
        statusCard.setPadding(dp(16), dp(15), dp(16), dp(15));
        statusCard.setBackground(shape(PANEL_ALT, Color.rgb(91, 61, 133), 20));
        LinearLayout.LayoutParams statusLp = lp(-1, -2); statusLp.topMargin = dp(22);
        root.addView(statusCard, statusLp);
        LinearLayout statusTop = new LinearLayout(this);
        statusTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView dot = text("●", 12, Color.rgb(190, 145, 255));
        statusTop.addView(dot);
        TextView caption = text("  СИСТЕМА АУДИО", 10, MUTED);
        caption.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        caption.setLetterSpacing(0.1f);
        statusTop.addView(caption);
        statusCard.addView(statusTop);
        status = text("Готов к запуску", 17, Color.WHITE);
        status.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        status.setPadding(0, dp(8), 0, dp(4));
        statusCard.addView(status);
        route = text("", 11, MUTED);
        route.setLineSpacing(dp(2), 1f);
        statusCard.addView(route);

        LinearLayout profileCard = makeCard(root, "01  /  ВЫБЕРИ ГОЛОС", "Выбери основу, затем подстрой высоту вручную.");
        String[] names={"Нейтральный","Мужской — ниже","Девушка — выше","Мультяшный высокий","Видео-образец — вручную"};
        preset = new Spinner(this);
        preset.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        preset.setBackground(shape(Color.rgb(45, 32, 68), Color.rgb(105, 76, 145), 13));
        preset.setPadding(dp(12), dp(4), dp(12), dp(4));
        profileCard.addView(preset, lp(-1, 50));
        preset.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> p){}
            public void onItemSelected(android.widget.AdapterView<?> p, View v,int pos,long id){
                selected=pos;
                float[] vals={1.0f,0.82f,1.18f,1.34f,1.0f};
                pitch=vals[pos];
                if(strength!=null) strength.setProgress((int)(pitch*100));
            }
        });

        LinearLayout tuneCard = makeCard(root, "02  /  НАСТРОЙКА ЗВУКА", "Меняй параметры и подбирай комфортное звучание.");
        addSliderTitle(tuneCard, "Высота голоса", "PITCH");
        strength = new SeekBar(this);
        styleSeek(strength); strength.setMax(150); strength.setProgress(100);
        tuneCard.addView(strength, lp(-1, 42));
        strength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){ pitch=Math.max(0.65f,Math.min(1.5f,p/100f)); }
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });
        addSliderTitle(tuneCard, "Шумовой порог", "GATE");
        noise = new SeekBar(this);
        styleSeek(noise); noise.setMax(80); noise.setProgress(12);
        tuneCard.addView(noise, lp(-1, 42));
        noise.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){ gate=p/1000f; }
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });

        TextView compareTitle = text("ПРОВЕРКА ЗВУКА ДО / ПОСЛЕ", 11, Color.rgb(202, 157, 255));
        compareTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        compareTitle.setPadding(0, dp(18), 0, dp(8));
        tuneCard.addView(compareTitle);
        TextView compareHint = text("Переключайся между исходным микрофоном и обработанным голосом.", 11, MUTED);
        compareHint.setPadding(0, 0, 0, dp(8));
        tuneCard.addView(compareHint);
        monitorMode = new RadioGroup(this);
        monitorMode.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton raw = new RadioButton(this);
        raw.setId(View.generateViewId());
        raw.setText("До обработки");
        raw.setTextColor(Color.WHITE);
        raw.setButtonTintList(android.content.res.ColorStateList.valueOf(PURPLE));
        RadioButton wet = new RadioButton(this);
        wet.setId(View.generateViewId());
        wet.setText("После обработки");
        wet.setTextColor(Color.WHITE);
        wet.setButtonTintList(android.content.res.ColorStateList.valueOf(PINK));
        monitorMode.addView(raw, new RadioGroup.LayoutParams(0, dp(48), 1));
        monitorMode.addView(wet, new RadioGroup.LayoutParams(0, dp(48), 1));
        monitorMode.check(wet.getId());
        monitorProcessed = true;
        monitorMode.setOnCheckedChangeListener((group, checkedId) -> monitorProcessed = checkedId == wet.getId());
        tuneCard.addView(monitorMode);
        noiseReduction = new CheckBox(this);
        noiseReduction.setText("Включить шумоподавление микрофона");
        noiseReduction.setTextColor(Color.WHITE);
        noiseReduction.setButtonTintList(android.content.res.ColorStateList.valueOf(PINK));
        noiseReduction.setChecked(true);
        noiseReductionEnabled = true;
        LinearLayout.LayoutParams nrLp = lp(-1, 48);
        nrLp.topMargin = dp(7);
        tuneCard.addView(noiseReduction, nrLp);
        TextView nrHint = text("Системный NoiseSuppressor Android подавляет постоянный фоновый шум. Эффект зависит от телефона и гарнитуры; полная тишина при разговоре не гарантируется.", 10, MUTED);
        nrHint.setLineSpacing(dp(2), 1f);
        tuneCard.addView(nrHint);
        noiseReduction.setOnCheckedChangeListener((button, checked) -> {
            noiseReductionEnabled = checked;
            NoiseSuppressor current = activeSuppressor;
            if (current != null) {
                try { current.setEnabled(checked); } catch (Exception ignored) {}
            }
            if (running.get()) status.setText(checked ? "Шумоподавление включено" : "Шумоподавление выключено");
        });

        LinearLayout actionCard = makeCard(root, "03  /  УПРАВЛЕНИЕ", "Запусти мониторинг, чтобы проверить аудиотракт.");
        Button start = new Button(this);
        start.setAllCaps(false);
        start.setText("▶   ВКЛЮЧИТЬ ОБРАБОТКУ");
        start.setTextColor(Color.WHITE);
        start.setTextSize(14);
        start.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        start.setBackground(shape(Color.rgb(133, 73, 220), Color.rgb(193, 139, 255), 15));
        start.setElevation(dp(4));
        actionCard.addView(start, lp(-1, 54));
        start.setOnClickListener(v -> { if(running.get()) stopAudio(); else startAudio(); });
        Button refresh = new Button(this);
        refresh.setAllCaps(false);
        refresh.setText("↻   Обновить аудиоустройство");
        refresh.setTextColor(Color.rgb(220, 202, 255));
        refresh.setTextSize(13);
        refresh.setBackground(shape(Color.rgb(48, 34, 72), Color.rgb(105, 77, 145), 14));
        LinearLayout.LayoutParams refreshLp = lp(-1, 48); refreshLp.topMargin = dp(10);
        actionCard.addView(refresh, refreshLp);
        refresh.setOnClickListener(v -> updateRoute());

        LinearLayout info = vertical();
        info.setPadding(dp(15), dp(14), dp(15), dp(14));
        info.setBackground(shape(Color.rgb(25, 20, 38), Color.rgb(73, 57, 98), 16));
        LinearLayout.LayoutParams infoLp = lp(-1, -2); infoLp.topMargin = dp(16);
        root.addView(info, infoLp);
        TextView infoTitle = text("ⓘ  ВАЖНО О ПОДКЛЮЧЕНИИ", 11, Color.rgb(199, 157, 255));
        infoTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        info.addView(infoTitle);
        TextView note=text("Android не позволяет обычному приложению подменять микрофон для Discord, MAX или PUBG. Эта версия обрабатывает и воспроизводит звук внутри приложения. Для передачи изменённого голоса в другие приложения потребуется совместимый внешний USB-аудиомикшер/виртуальный микрофон либо системная интеграция.",11,MUTED);
        note.setLineSpacing(dp(3), 1f);
        note.setPadding(0, dp(8), 0, 0);
        info.addView(note);

        TextView footer = text("VOICE X PRO  •  AUDIO LAB", 9, Color.rgb(111, 94, 139));
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(20), 0, 0);
        root.addView(footer);
    }

    private LinearLayout makeCard(LinearLayout root, String heading, String hint) {
        LinearLayout card = vertical();
        card.setPadding(dp(16), dp(16), dp(16), dp(15));
        card.setBackground(shape(PANEL, Color.rgb(65, 48, 91), 19));
        LinearLayout.LayoutParams p = lp(-1, -2); p.topMargin = dp(15);
        root.addView(card, p);
        TextView h = text(heading, 11, Color.rgb(202, 157, 255));
        h.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        h.setLetterSpacing(0.06f);
        card.addView(h);
        TextView desc = text(hint, 11, MUTED);
        desc.setPadding(0, dp(6), 0, dp(13));
        card.addView(desc);
        return card;
    }

    private void addSliderTitle(LinearLayout card, String title, String code) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView left = text(title, 13, Color.WHITE);
        left.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        TextView right = text(code, 9, Color.rgb(167, 130, 210));
        right.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.addView(right);
        LinearLayout.LayoutParams p = lp(-1, -2); p.topMargin = dp(5);
        card.addView(row, p);
    }

    private void styleSeek(SeekBar s) {
        if (Build.VERSION.SDK_INT >= 21) {
            s.setProgressTintList(android.content.res.ColorStateList.valueOf(PURPLE));
            s.setThumbTintList(android.content.res.ColorStateList.valueOf(PINK));
            s.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(77, 62, 95)));
        }
    }

    private void updateRoute() {
        String device = audioManager.isBluetoothScoOn() ? "Bluetooth SCO" : (audioManager.isWiredHeadsetOn() ? "Проводная гарнитура" : "Системный аудиомаршрут");
        route.setText("Вход/выход: " + device + "\nДоступность микрофона зависит от подключённого адаптера.");
    }

    private void startAudio() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 10); return;
        }
        int rate=44100;
        int min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        if(min<=0){ status.setText("Микрофон не поддерживается"); return; }
        AudioRecord rec = null;
        AudioTrack track = null;
        NoiseSuppressor suppressor = null;
        try {
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
            if (Build.VERSION.SDK_INT < 31) { audioManager.startBluetoothSco(); audioManager.setBluetoothScoOn(true); }
            rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,min*2);
            track = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                min*2,AudioTrack.MODE_STREAM,AudioManager.AUDIO_SESSION_ID_GENERATE);
            if(rec.getState()!=AudioRecord.STATE_INITIALIZED || track.getState()!=AudioTrack.STATE_INITIALIZED) throw new IllegalStateException("Не удалось открыть аудиоустройство");
            // Use the Android platform noise suppressor when the device exposes it.
            // Failure to create this optional effect must not prevent microphone monitoring.
            try {
                if (NoiseSuppressor.isAvailable()) {
                    suppressor = NoiseSuppressor.create(rec.getAudioSessionId());
                    if (suppressor != null) suppressor.setEnabled(noiseReductionEnabled);
                }
            } catch (Exception effectError) {
                suppressor = null;
            }
            final AudioRecord audioIn = rec;
            final AudioTrack audioOut = track;
            final NoiseSuppressor ns = suppressor;
            activeSuppressor = ns;
            running.set(true);
            audioIn.startRecording();
            audioOut.play();
            audioThread=new Thread(() -> {
                short[] in=new short[Math.max(256,min/2)], out=new short[Math.max(256,min/2)];
                float prev=0, dc=0;
                try {
                    while(running.get()) {
                        int n=audioIn.read(in,0,in.length);
                        if(n==AudioRecord.ERROR_DEAD_OBJECT) {
                            runOnUiThread(() -> status.setText("Аудиоустройство отключилось"));
                            break;
                        }
                        if(n<=0) continue;
                        boolean processed = monitorProcessed;
                        float ratio=pitch;
                        for(int i=0;i<n;i++){
                            float x=in[i]/32768f;
                            if(processed) {
                                // Basic gate + DC removal; Android NoiseSuppressor handles supported acoustic noise reduction.
                                dc=0.995f*dc+0.005f*x;
                                x-=dc;
                                if(Math.abs(x)<gate) x=0;
                                x=0.85f*x+0.15f*prev;
                                prev=x;
                                if (Math.abs(ratio-1.0f)>0.001f) {
                                    int sourceIndex=Math.min(n-1,(int)(i*ratio));
                                    x=in[sourceIndex]/32768f;
                                    x-=dc;
                                    if(Math.abs(x)<gate) x=0;
                                }
                            }
                            out[i]=(short)(Math.max(-1f,Math.min(1f,x))*32767);
                        }
                        int written=audioOut.write(out,0,n);
                        if(written<0) break;
                    }
                } catch (Exception e) {
                    runOnUiThread(() -> status.setText("Ошибка аудиопотока"));
                } finally {
                    try { audioIn.stop(); } catch(Exception ignored) {}
                    try { audioOut.pause(); audioOut.flush(); audioOut.stop(); } catch(Exception ignored) {}
                    audioIn.release();
                    audioOut.release();
                    if(ns!=null) ns.release();
                    if(activeSuppressor==ns) activeSuppressor=null;
                    running.set(false);
                    runOnUiThread(() -> {
                        if (!isFinishing()) status.setText("Обработка остановлена");
                        updateRoute();
                    });
                }
            },"VoiceX-Audio");
            audioThread.start();
            status.setText((noiseReductionEnabled && suppressor == null
                    ? "Мониторинг включён • системный шумодав недоступен"
                    : "Мониторинг включён • " + rate + " Hz"));
        } catch(Exception e) {
            running.set(false);
            if (suppressor != null) suppressor.release();
            activeSuppressor = null;
            if (rec != null) rec.release();
            if (track != null) track.release();
            status.setText("Ошибка аудио: "+e.getMessage());
            audioManager.setMode(AudioManager.MODE_NORMAL);
        }
    }

    private void stopAudio() {
        running.set(false);
        if(audioThread!=null) try{audioThread.join(500);}catch(InterruptedException ignored){}
        if(Build.VERSION.SDK_INT<31){ try{audioManager.stopBluetoothSco(); audioManager.setBluetoothScoOn(false);}catch(Exception ignored){} }
        audioManager.setMode(AudioManager.MODE_NORMAL);
        status.setText("Обработка выключена"); updateRoute();
    }

    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
        super.onRequestPermissionsResult(r,p,g);
        if(r==10 && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED) startAudio();
        else status.setText("Нужно разрешение на микрофон");
    }
    @Override protected void onDestroy(){ stopAudio(); super.onDestroy(); }
}

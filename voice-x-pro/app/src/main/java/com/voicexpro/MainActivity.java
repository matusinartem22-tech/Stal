package com.voicexpro;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.*;
import android.bluetooth.BluetoothProfile;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread audioThread;
    private AudioManager audioManager;
    private TextView status, route;
    private Spinner preset;
    private SeekBar strength, noise;
    private volatile float pitch = 1.0f, gate = 0.012f;
    private volatile int selected = 0;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        audioManager = (AudioManager)getSystemService(AUDIO_SERVICE);
        getWindow().getDecorView().setSystemUiVisibility(0);
        getWindow().setStatusBarColor(Color.rgb(10,14,20));
        getWindow().setNavigationBarColor(Color.rgb(10,14,20));
        buildUi();
        updateRoute();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24,28,24,20);
        root.setBackgroundColor(Color.rgb(10,14,20));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        TextView logo = text("VOICE X PRO", 28, Color.WHITE);
        logo.setGravity(Gravity.CENTER);
        root.addView(logo);
        TextView sub = text("MIC FX  •  LOW LATENCY  •  ANDROID", 11, Color.rgb(80,210,180));
        sub.setGravity(Gravity.CENTER);
        root.addView(sub);

        status = text("Готов к запуску", 15, Color.WHITE);
        status.setPadding(0,28,0,12); root.addView(status);
        route = text("",13,Color.LTGRAY); root.addView(route);

        root.addView(text("Голосовой профиль",18,Color.WHITE));
        String[] names={"Нейтральный","Мужской — ниже","Девушка — выше","Мультяшный высокий","Видео-образец (настройка вручную)"};
        preset = new Spinner(this);
        preset.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        root.addView(preset);
        preset.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> p){}
            public void onItemSelected(android.widget.AdapterView<?> p, android.view.View v,int pos,long id){
                selected=pos;
                float[] vals={1.0f,0.82f,1.18f,1.34f,1.0f};
                pitch=vals[pos];
                if(strength!=null) strength.setProgress((int)(pitch*100));
            }
        });

        root.addView(text("Высота голоса",15,Color.WHITE));
        strength = new SeekBar(this); strength.setMax(150); strength.setProgress(100); root.addView(strength);
        strength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){ pitch=Math.max(0.65f,Math.min(1.5f,p/100f)); }
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });
        root.addView(text("Шумовой порог",15,Color.WHITE));
        noise = new SeekBar(this); noise.setMax(80); noise.setProgress(12); root.addView(noise);
        noise.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){ gate=p/1000f; }
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });

        Button start = new Button(this); start.setText("▶  ВКЛЮЧИТЬ ОБРАБОТКУ"); root.addView(start);
        start.setOnClickListener(v -> { if(running.get()) stopAudio(); else startAudio(); });
        Button refresh = new Button(this); refresh.setText("Обновить аудиоустройство"); root.addView(refresh);
        refresh.setOnClickListener(v -> updateRoute());

        TextView note=text("Важно: Android не позволяет обычному приложению подменять микрофон для Discord, MAX или PUBG. Эта версия обрабатывает и воспроизводит звук внутри приложения для проверки цепочки микрофона и эффектов. Для передачи обработанного голоса в другие приложения потребуется совместимый внешний USB-аудиомикшер/виртуальный микрофон либо системная интеграция.",12,Color.rgb(190,195,205));
        note.setPadding(0,22,0,0); root.addView(note);
    }

    private TextView text(String s,int size,int color){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); return t; }

    private void updateRoute() {
        String device = audioManager.isBluetoothScoOn() ? "Bluetooth SCO" : (audioManager.isWiredHeadsetOn() ? "Проводная гарнитура" : "Системный аудиомаршрут");
        route.setText("Выход/вход: " + device + "\nBluetooth и проводные устройства поддерживаются Android; доступность микрофона зависит от адаптера.");
    }

    private void startAudio() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 10); return;
        }
        int rate=44100;
        int min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        if(min<=0){ status.setText("Микрофон не поддерживается"); return; }
        try {
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
            if (Build.VERSION.SDK_INT < 31) { audioManager.startBluetoothSco(); audioManager.setBluetoothScoOn(true); }
            AudioRecord rec=new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,min*2);
            AudioTrack track=new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                min*2,AudioTrack.MODE_STREAM,AudioManager.AUDIO_SESSION_ID_GENERATE);
            if(rec.getState()!=AudioRecord.STATE_INITIALIZED || track.getState()!=AudioTrack.STATE_INITIALIZED) throw new IllegalStateException("Не удалось открыть аудиоустройство");
            running.set(true); rec.startRecording(); track.play();
            audioThread=new Thread(() -> {
                short[] in=new short[min/2], out=new short[min/2];
                float prev=0, dc=0;
                while(running.get()) {
                    int n=rec.read(in,0,in.length);
                    if(n<=0) continue;
                    float ratio=pitch;
                    for(int i=0;i<n;i++){
                        float x=in[Math.min(n-1,(int)(i*ratio))]/32768f;
                        dc=0.995f*dc+0.005f*x;
                        x-=dc;
                        float mag=Math.abs(x);
                        if(mag<gate) x=0;
                        x=0.85f*x+0.15f*prev; prev=x;
                        out[i]=(short)(Math.max(-1f,Math.min(1f,x))*32767);
                    }
                    track.write(out,0,n);
                }
                try{rec.stop();}catch(Exception ignored){}
                rec.release(); track.stop(); track.release();
            },"VoiceX-Audio");
            audioThread.start();
            status.setText("Обработка включена • " + rate + " Hz");
        } catch(Exception e) { running.set(false); status.setText("Ошибка аудио: "+e.getMessage()); audioManager.setMode(AudioManager.MODE_NORMAL); }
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

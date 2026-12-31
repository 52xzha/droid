package local.cactus.recorder;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.*;
import android.view.Gravity;
import java.io.*;
import java.nio.*;
import java.util.*;

public final class Main extends Activity {
    private static final String MIC=android.Manifest.permission.RECORD_AUDIO;
    private static final int RATE=16000;
    private volatile boolean recording;
    private TextView clock,detail;
    private Button toggle,listen;
    private Uri latest;
    private volatile boolean visible,playing;
    private TextView label(String text,int size){
        TextView t=new TextView(this); t.setText(text); t.setTextSize(size); t.setGravity(Gravity.CENTER);
        t.setTextColor(getColor(android.R.color.system_neutral1_50)); t.setPadding(0,22,0,22); return t;
    }
    public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER); l.setPadding(48,24,48,24);
        l.setBackgroundColor(getColor(android.R.color.system_neutral1_900));
        l.addView(label("Диктофон",28)); clock=label("00:00",48); l.addView(clock);
        detail=label("WAV  •  16 кГц  •  Моно\nПри выходе запись сохранится",15);l.addView(detail);
        toggle=new Button(this); toggle.setText("Начать запись");toggle.setAllCaps(false);
        l.addView(toggle,-1,-2);listen=new Button(this);listen.setText("Прослушать");listen.setAllCaps(false);
        String last=getPreferences(0).getString("last",null);
        if(last!=null)latest=Uri.parse(last);
        listen.setEnabled(latest!=null);l.addView(listen,-1,-2);setContentView(l);
        toggle.setOnClickListener(v->{
            if(recording){stop();return;}
            if(checkSelfPermission(MIC)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{MIC},1);return;}
            begin();
        });
        listen.setOnClickListener(v->{if(playing)playing=false;else play();});
    }
    public void onRequestPermissionsResult(int code,String[] names,int[] grants){
        super.onRequestPermissionsResult(code,names,grants);
        if(code==1 && grants.length>0 && grants[0]==PackageManager.PERMISSION_GRANTED && visible)begin();
        else detail.setText("Для записи разрешите доступ к микрофону");
    }
    protected void onStart(){super.onStart();visible=true;}
    protected void onStop(){visible=false;playing=false;if(recording)stop();super.onStop();}
    private void play(){
        if(recording || latest==null)return;
        playing=true;toggle.setEnabled(false);listen.setText("Остановить");
        detail.setText("Воспроизведение");
        new Thread(()->{
            AudioTrack track=null;
            try(DataInputStream input=new DataInputStream(getContentResolver().openInputStream(latest))){
                byte[] hdr=new byte[44];input.readFully(hdr);
                ByteBuffer h=ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN);
                if(h.getInt(0)!=0x46464952 || h.getInt(8)!=0x45564157 || h.getInt(36)!=0x61746164 ||
                   h.getInt(24)!=RATE || h.getShort(22)!=1 || h.getShort(20)!=1 || h.getShort(34)!=16)
                    throw new IOException("Ожидался файл диктофона");
                int left=h.getInt(40);
                if(left<=0 || left>RATE*7200 || (left&1)!=0)throw new IOException("Некорректная длина");
                AudioFormat fmt=new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setSampleRate(RATE).build();
                track=new AudioTrack.Builder().setAudioFormat(fmt).setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setBufferSizeInBytes(Math.max(6400,AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT))).build();
                track.play();
                byte[] data=new byte[3200];
                int readTotal=0;
                while(playing && visible && left>0){
                    int count=Math.min(left,data.length);input.readFully(data,0,count);
                    for(int i=0;i<count && playing;){
                        int w=track.write(data,i,count-i,AudioTrack.WRITE_BLOCKING);
                        if(w<=0)throw new IOException("Ошибка вывода "+w);
                        i+=w;readTotal+=w;
                    }
                    left-=count;
                }
                long end=android.os.SystemClock.elapsedRealtime()+1500;
                while(playing && visible && track.getPlaybackHeadPosition()<readTotal/2 &&
                      android.os.SystemClock.elapsedRealtime()<end)Thread.sleep(20);
                runOnUiThread(()->detail.setText("Recordings / Cactus"));
            }catch(Exception e){
                runOnUiThread(()->detail.setText("Не удалось воспроизвести. "+e.getMessage()));
            }finally{
                if(track!=null)track.release();
                runOnUiThread(()->{playing=false;toggle.setEnabled(true);listen.setText("Прослушать");});
            }
        }).start();
    }
    private void stop(){toggle.setEnabled(false);recording=false;detail.setText("Сохранение…");}
    private void begin(){
        if(recording)return;
        recording=true;listen.setEnabled(false);toggle.setText("Остановить и сохранить");detail.setText("Идёт запись");
        new Thread(()->{
            File tmp=new File(getCacheDir(),UUID.randomUUID()+".wav");
            try {
                record(tmp);
                Uri uri=save(tmp);
                getPreferences(0).edit().putString("last",uri.toString()).apply();
                runOnUiThread(()->{latest=uri;detail.setText("Сохранено в Recordings / Cactus");});
            }catch(Exception e){
                runOnUiThread(()->detail.setText("Запись не сохранена. "+e.getMessage()));
            }finally{
                tmp.delete();
                runOnUiThread(()->{recording=false;toggle.setText("Начать запись");toggle.setEnabled(true);listen.setEnabled(latest!=null);});
            }
        }).start();
    }
    private void record(File file)throws IOException{
        int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        if(min<0)throw new IOException("Недоступен формат микрофона");
        AudioRecord mic=new AudioRecord(MediaRecorder.AudioSource.MIC,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,8192));
        try(RandomAccessFile out=new RandomAccessFile(file,"rw")){
            out.seek(44);
            mic.startRecording();
            if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("Микрофон недоступен");
            byte[] buf=new byte[3200]; int n=0;
            while(recording && n<2*RATE*3600){
                int got=mic.read(buf,0,buf.length);
                if(got<=0)throw new IOException("Ошибка аудиовхода "+got);
                out.write(buf,0,got);n+=got;
                int seconds=n/(RATE*2);
                runOnUiThread(()->clock.setText(String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60)));
            }
            mic.stop();
            if(n==0)throw new IOException("Нет данных");
            out.seek(0);
            out.write(ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).putInt(0x46464952).putInt(n+36)
                .putInt(0x45564157).putInt(0x20746d66).putInt(16).putShort((short)1).putShort((short)1)
                .putInt(RATE).putInt(2*RATE).putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(n).array());
        }finally{mic.release();}
    }
    private Uri save(File tmp)throws IOException{
        ContentResolver cr=getContentResolver();ContentValues v=new ContentValues();
        v.put("_display_name","Cactus-"+System.currentTimeMillis()+".wav");v.put("mime_type","audio/wav");
        v.put("relative_path","Recordings/Cactus");v.put("is_pending",1);
        Uri uri=cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,v);
        if(uri==null)throw new IOException("Хранилище недоступно");
        try{
            try(InputStream in=new FileInputStream(tmp);OutputStream out=cr.openOutputStream(uri)){in.transferTo(out);}
            v.clear();v.put("is_pending",0);if(cr.update(uri,v,null,null)!=1)throw new IOException("Ошибка сохранения");
            return uri;
        }catch(Exception e){cr.delete(uri,null,null);throw e;}
    }
}

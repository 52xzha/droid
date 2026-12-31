package local.cactus.boot;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.zip.*;

public final class Main extends Activity {
    private final Uri[] selected=new Uri[2];
    private final TextView[] labels=new TextView[2];
    private final Button[] buttons=new Button[23];
    private CheckBox showBar, showPercent;
    private Uri sound;
    private boolean bar, percent;
    private int progress;
    private static final int FPS=20, INTRO_SECONDS=4, LOOP_SECONDS=2;
    private TextView memory;
    @Override protected void onResume(){
        super.onResume();
        android.app.ActivityManager.MemoryInfo info=new android.app.ActivityManager.MemoryInfo();
        getSystemService(android.app.ActivityManager.class).getMemoryInfo(info);
        memory.setText("Доступно "+info.availMem/1048576+" из "+info.totalMem/1048576+" МиБ ОЗУ");
    }
    private TextView status;
    private LinearLayout stack;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView line(String text,int size,int margin){
        TextView v=new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(getColor(size>=19?android.R.color.system_neutral1_50:android.R.color.system_neutral2_200));
        v.setPadding(0,dp(margin),0,dp(6));
        stack.addView(v);
        return v;
    }
    private void button(int id,String name,View.OnClickListener action){
        Button b=new Button(this);
        buttons[id]=b;
        b.setText(name);
        b.setAllCaps(false);
        b.setTextColor(getColor(id==2?android.R.color.system_accent1_900:android.R.color.system_accent1_100));
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(22));
        bg.setColor(getColor(id==2?android.R.color.system_accent1_200:android.R.color.system_neutral2_800));
        b.setBackground(bg);
        b.setOnClickListener(action);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));
        lp.topMargin=dp(8);
        stack.addView(b,lp);
    }
    private void settings(String action,String pkg){
        Intent intent=new Intent(action);
        if(pkg!=null)intent.setData(Uri.parse("package:"+pkg));
        try{ startActivity(intent); }
        catch(ActivityNotFoundException e){Toast.makeText(this,"Этот раздел недоступен",Toast.LENGTH_SHORT).show();}
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(getColor(android.R.color.system_neutral1_900));
        stack=new LinearLayout(this);
        stack.setOrientation(LinearLayout.VERTICAL);
        stack.setPadding(dp(20),dp(16),dp(20),dp(36));
        scroll.addView(stack);
        setContentView(scroll);
        line("Управление телефоном",28,8);
        line("Redmi 6A  •  Android "+android.os.Build.VERSION.RELEASE,15,0);
        memory=line("",15,0);
        line("Обновление безопасности • "+android.os.Build.VERSION.SECURITY_PATCH,15,0);
        line("Сервисы Google",20,18);
        line("В карточке приложения можно настроить расход батареи, фоновый трафик и разрешения. Ограничения могут задерживать уведомления.",15,0);
        button(12,"Экономия ресурсов",v->{
            try {startActivity(new Intent().setClassName("local.cactus.parts","local.cactus.parts.Main"));}
            catch(ActivityNotFoundException e){status.setText("Модуль экономии отсутствует в системе.");}
        });
        button(6,"Сервисы Google Play",v->settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,"com.google.android.gms"));
        button(7,"Google Play Маркет",v->settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,"com.android.vending"));
        line("Система",20,18);
        button(8,"Приложения по умолчанию",v->settings(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,null));
        button(9,"Блокировка экрана",v->settings(Settings.ACTION_SECURITY_SETTINGS,null));
        button(10,"Экран и яркость",v->settings(Settings.ACTION_DISPLAY_SETTINGS,null));
        button(13,"Wi-Fi",v->settings(Settings.ACTION_WIFI_SETTINGS,null));
        button(14,"Звук и вибрация",v->settings(Settings.ACTION_SOUND_SETTINGS,null));
        button(15,"Диктофон",v->{
            try {startActivity(new Intent().setClassName("local.cactus.recorder","local.cactus.recorder.Main"));}
            catch(ActivityNotFoundException e){Toast.makeText(this,"Диктофон не установлен",Toast.LENGTH_SHORT).show();}
        });
        button(16,"Об устройстве",v->settings(Settings.ACTION_DEVICE_INFO_SETTINGS,null));
        button(18,"Выбор голосового помощника",v->settings("android.settings.VOICE_INPUT_SETTINGS",null));
        button(19,"Chrome в Google Play",v->{
            try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id=com.android.chrome")).setPackage("com.android.vending"));}
            catch(ActivityNotFoundException e){Toast.makeText(this,"Google Play недоступен",Toast.LENGTH_SHORT).show();}
        });
        line("Загрузка Android",24,24);
        line("После логотипа Xiaomi. Первые 4 секунды видео, затем повтор последних 2 секунд. Для фото и анимации выберите два файла. Края останутся видны.",15,4);
        for(int i=0;i<2;i++){
            final int slot=i;
            line(i==0?"1   Логотип":"2   Анимация",20,16);
            labels[i]=line(i==0?"Google • до 2 секунд":"Google • повтор до запуска",14,0);
            button(i,"Выбрать фото или видео",v->{
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                    .putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*"})
                    .addCategory(Intent.CATEGORY_OPENABLE);
                try {startActivityForResult(pick,slot+10);}
                catch(ActivityNotFoundException e){status.setText("Установите системное приложение «Файлы».");}
            });
        }
        button(11,"Один файл на оба этапа",v->{
            if(selected[0]==null){status.setText("Сначала выберите файл для логотипа.");return;}
            selected[1]=selected[0];
            labels[1].setText("Как на первом этапе");
            status.setText("Нажмите «Применить», чтобы сохранить оба этапа.");
        });
        showBar=new CheckBox(this);
        showBar.setText("Полоса воспроизведения");
        showBar.setChecked(true);
        stack.addView(showBar);
        showPercent=new CheckBox(this);
        showPercent.setText("Процент вступления");
        stack.addView(showPercent);
        line("Процент показывает ход вступления. Время запуска Android может отличаться.",14,4);
        button(20,"Выбрать звук WAV",v->{
            try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*")
                .addCategory(Intent.CATEGORY_OPENABLE),21);}
            catch(ActivityNotFoundException e){status.setText("Нет приложения для выбора файлов.");}
        });
        button(21,"Без звука",v->{sound=null;status.setText("Звук выключен.");});
        button(22,"Журнал последней установки",v->{
            File log=new File(getCacheDir(),"install.log");
            try(BufferedReader r=new BufferedReader(new FileReader(log))){
                StringBuilder last=new StringBuilder();String row;
                while((row=r.readLine())!=null){
                    last.append(row).append('\n');
                    if(last.length()>2000)last.delete(0,last.length()-2000);
                }
                status.setText(last.length()==0?"Журнал пуст.":last.toString());
            }catch(IOException e){status.setText("Журнал появится после установки заставки.");}
        });
        status=line("Для применения нужен Magisk. Звук для своих файлов и яблока — PCM WAV, до 4 секунд. Google сбрасывает оформление и звук.",15,18);
        button(17,"Посмотреть выбранный файл",v->{
            Uri uri=selected[1]!=null?selected[1]:selected[0];
            if(uri==null){status.setText("Сначала выберите фото или видео.");return;}
            try {startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,getContentResolver().getType(uri))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
            catch(ActivityNotFoundException e){status.setText("Нет приложения для просмотра этого формата.");}
        });
        button(2,"Применить",v->prepare(0));
        button(3,"Применить яблоко",v->prepare(1));
        button(4,"Сбросить на Google",v->prepare(2));
        button(5,"Очистить выбор",v->clear());
    }
    private void clear(){
        Arrays.fill(selected,null);
        sound=null;
        labels[0].setText("Google • до 2 секунд");
        labels[1].setText("Google • повтор до запуска");
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==21 && result==RESULT_OK && data!=null && data.getData()!=null){
            sound=data.getData();status.setText("Звук выбран. Формат проверится при применении.");return;
        }
        if(result!=RESULT_OK || data==null || data.getData()==null || request<10 || request>11)return;
        int i=request-10;
        selected[i]=data.getData();
        labels[i].setText(video(selected[i])?(i==0?"Видео • до 4 секунд":"Видео • до 2 секунд по кругу"):"Выбрано фото");
    }
    private boolean video(Uri uri){
        String type=getContentResolver().getType(uri);
        return type!=null && type.startsWith("video/");
    }
    private void prepare(int mode){
        if(mode==0 && selected[0]==null && selected[1]==null){status.setText("Сначала выберите фото или видео.");return;}
        bar=showBar.isChecked();percent=showPercent.isChecked();
        showBar.setEnabled(false);showPercent.setEnabled(false);
        for(Button b:buttons){b.setEnabled(false);b.setAlpha(.55f);}
        status.setText("Подготовка кадров…");
        new Thread(()->{
            try {
                File animation=new File(getCacheDir(),"bootanimation.zip");
                if(mode!=2) custom(animation,mode==1);
                else try(InputStream input=getAssets().open("pixel.zip");
                         OutputStream output=new FileOutputStream(animation)){input.transferTo(output);}
                install(animation);
                runOnUiThread(()->{
                    clear();
                    status.setText("Сохранено в Magisk. Заставка появится после перезагрузки.");
                });
            }catch(Exception e){
                runOnUiThread(()->status.setText("Не удалось применить. "+(e.getMessage()==null?"Проверьте файл и доступ Magisk.":e.getMessage())));
            }finally{
                runOnUiThread(()->{showBar.setEnabled(true);showPercent.setEnabled(true);for(Button b:buttons){b.setEnabled(true);b.setAlpha(1f);}});
            }
        }).start();
    }
    private void custom(File file,boolean apple)throws Exception{
        try(Stored out=new Stored(file)){
            boolean introVideo=!apple && selected[0]!=null && video(selected[0]);
            out.text("desc.txt","360 720 "+FPS+"\np 1 "+(introVideo||bar||percent?0:2*FPS-1)+" part0 #000000\np 0 0 part1 #000000\n");
            if(sound!=null)try(InputStream input=getContentResolver().openInputStream(sound)){
                if(input==null)throw new IOException("Не удалось открыть звук.");
                out.add("part0/audio.wav",Wave.read(input));
            }
            for(int i=0;i<2;i++){
                progress=100;
                Uri uri=apple?null:selected[i];
                if(uri==null){
                    try(InputStream in=getAssets().open(apple?"mark.png":"google.png")){
                        still(out,BitmapFactory.decodeStream(in),i,true);
                    }
                }else if(video(uri)){
                    try(MediaMetadataRetriever media=new MediaMetadataRetriever()){
                        media.setDataSource(this,uri);
                        String duration=media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                        if(duration==null || !"yes".equals(media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)))
                            throw new IOException("Не удалось открыть видеодорожку. Попробуйте MP4 с H.264.");
                        long ms=Long.parseLong(duration);
                        if(ms<=0)throw new IOException("Видео пустое.");
                        boolean shared=i==1 && uri.equals(selected[0]);
                        long start=shared?Math.max(0,Math.min(ms,INTRO_SECONDS*1000L)-LOOP_SECONDS*1000L):0;
                        long length=Math.min((i==0?INTRO_SECONDS:LOOP_SECONDS)*1000L,ms-start);
                        int frames=(int)((length*FPS+999)/1000);
                        for(int f=0;f<frames;f++){
                            if(isDestroyed())throw new IOException("Подготовка отменена.");
                            long timeUs=start*1000+f*1000000L/FPS;
                            Bitmap bitmap=media.getScaledFrameAtTime(timeUs,MediaMetadataRetriever.OPTION_CLOSEST,360,720);
                            if(bitmap==null) bitmap=media.getScaledFrameAtTime(timeUs,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,360,720);
                            progress=i==0?(f+1)*100/frames:100;
                            frame(out,bitmap,i,f,false,true);
                            if(f%5==0 || f==frames-1){
                                String progress="Этап "+(i+1)+" из 2 • кадр "+(f+1)+" из "+frames;
                                runOnUiThread(()->status.setText(progress));
                            }
                        }
                    }
                }else{
                    Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        decoder.setTargetSampleSize(Math.max(1,Math.max(info.getSize().getWidth()/360,info.getSize().getHeight()/640)));
                    });
                    still(out,bitmap,i,false);
                }
            }
        }
        if(file.length()>32L*1024*1024)throw new IOException("Слишком большой файл.");
    }
    private void still(Stored out,Bitmap image,int part,boolean mark)throws IOException{
        if(image==null)throw new IOException("Фото недоступно.");
        int n=(part==0 && (bar||percent))?2*FPS:1;
        try{
            for(int j=0;j<n;j++){
                progress=(j+1)*100/n;
                frame(out,image,part,j,mark,false);
            }
        }finally{image.recycle();}
    }
    private void frame(Stored out,Bitmap image,int part,int index,boolean mark,boolean videoFrame)throws IOException{
        if(image==null)throw new IOException("Не удалось прочитать кадр.");
        Bitmap canvas=Bitmap.createBitmap(360,720,Bitmap.Config.ARGB_8888);
        try {
            Canvas c=new Canvas(canvas);
            c.drawColor(Color.BLACK);
            float scale=mark?151f/image.getWidth():Math.min(360f/image.getWidth(),720f/image.getHeight());
            float x=image.getWidth()*scale/2, y=image.getHeight()*scale/2;
            c.drawBitmap(image,null,new RectF(180-x,360-y,180+x,360+y),new Paint(Paint.FILTER_BITMAP_FLAG));
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            if(bar){
                p.setColor(0x99000000);c.drawRoundRect(66,563,294,571,4,4,p);
                p.setColor(Color.WHITE);c.drawRoundRect(68,565,68+224*progress/100f,569,2,2,p);
            }
            if(percent){
                p.setColor(Color.WHITE);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(17);
                p.setShadowLayer(3,0,1,Color.BLACK);c.drawText(progress+"%",180,599,p);
            }
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            if(!canvas.compress(videoFrame?Bitmap.CompressFormat.JPEG:Bitmap.CompressFormat.PNG,videoFrame?90:100,data))
                throw new IOException("Не удалось сохранить кадр.");
            out.add(String.format(Locale.ROOT,"part%d/%04d.%s",part,index,videoFrame?"jpg":"png"),data.toByteArray());
        } finally {if(videoFrame)image.recycle();canvas.recycle();}
    }
    private void install(File animation)throws Exception{
        File module=new File(getCacheDir(),"cactus_boot.zip");
        try(Stored out=new Stored(module)){
            out.text("module.prop","id=cactus_boot\nname=Cactus Boot\nversion=1.0\nversionCode=1\nauthor=Cactus\ndescription=Android boot animation\n");
            out.addFile("system/product/media/bootanimation.zip",animation);
            out.addFile("system/product/media/bootanimation-dark.zip",animation);
        }
        runOnUiThread(()->status.setText("Ожидание разрешения Magisk…"));
        File log=new File(getCacheDir(),"install.log");
        String path=module.getCanonicalPath();
        if(!path.matches("/[a-zA-Z0-9_./-]+"))throw new IOException("Проверьте путь приложения.");
        Process process;
        try{
            String su=new File("/debug_ramdisk/su").canExecute()?"/debug_ramdisk/su":"su";
            String magisk=su.startsWith("/")?"/debug_ramdisk/magisk":"magisk";
            process=new ProcessBuilder(su,"-c",magisk+" --install-module "+path)
                .redirectErrorStream(true).redirectOutput(log).start();
        }catch(IOException e){throw new IOException("Сначала установите Magisk и включите root.");}
        if(!process.waitFor(90,TimeUnit.SECONDS)){process.destroy();throw new IOException("Время ожидания Magisk истекло.");}
        if(process.exitValue()!=0)throw new IOException("Magisk не установил модуль. Проверьте разрешение root.");
    }
}

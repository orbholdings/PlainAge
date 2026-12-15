package uk.co.plainage.preview;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.*;
import java.time.LocalDate;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

@SuppressWarnings("deprecation")
public final class Scan extends Activity {
    static final ExecutorService worker=Executors.newSingleThreadExecutor();
    Camera camera;
    int mode,rotation,generation;
    
    Bitmap doc,selfie;
    LinearLayout panel;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        menu();
    }
    void page(String title){
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Wallet.paper);
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(24*getResources().getDisplayMetrics().density);
        panel.setPadding(pad,pad,pad,pad);scroll.addView(panel);
        scroll.setOnApplyWindowInsetsListener((v,w)->{Insets a=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);return w;});
        setContentView(scroll);label(title,25);
    }
    void label(String text,int size){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(Wallet.ink);
        t.setPadding(0,12,0,16);panel.addView(t);
    }
    void action(String title,Runnable task){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(Wallet.ink);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Wallet.mint));b.setFilterTouchesWhenObscured(true);
        b.setOnClickListener(v->task.run());panel.addView(b);
    }
    void menu(){
        release();forget();page("Document reader   /   Local test");
        label("Use a fictional sample. Images stay in memory. Reading the date cannot prove identity or issue an age pass.",16);
        String[] names={"Passport  ·  bottom two lines","UK driving licence  ·  field 3","Other photo ID  ·  DOB in DD/MM/YYYY"};
        for(int i=0;i<3;i++){int index=i;action(names[i],()->{
            mode=index;
            if(checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{android.Manifest.permission.CAMERA},8);
            else preview(false);
        });}
        action("Back to wallet",this::finish);
    }
    public void onRequestPermissionsResult(int code,String[] p,int[] result){
        if(result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED)preview(false);
        else error("Camera permission is required for scanning.");
    }
    void release(){if(camera!=null){Camera c=camera;camera=null;c.release();}}
    void forget(){generation++;doc=null;selfie=null;}
    protected void onStop(){super.onStop();release();forget();finish();}
    void error(String why){release();forget();page("Unable to read");label(why,17);action("Try again",this::menu);}
    void preview(boolean face){
        
        page(face?"Optional selfie for visual comparison":"Fill the frame with the text. Avoid glare.");
        LinearLayout row=new LinearLayout(this);
        SurfaceView view=new SurfaceView(this);
        int height=(int)(getResources().getDisplayMetrics().heightPixels*0.51);
        row.addView(view,new LinearLayout.LayoutParams(0,height,1));
        Button capture=new Button(this);capture.setText("Capture");capture.setEnabled(false);
        row.addView(capture);panel.addView(row);action("Cancel and clear",this::menu);
        view.getHolder().addCallback(new SurfaceHolder.Callback(){
            public void surfaceCreated(SurfaceHolder holder){
                try{
                    Camera.CameraInfo info=new Camera.CameraInfo();
                    int id=0;
                    for(;id<Camera.getNumberOfCameras();id++){
                        Camera.getCameraInfo(id,info);
                        if(info.facing==(face?Camera.CameraInfo.CAMERA_FACING_FRONT:Camera.CameraInfo.CAMERA_FACING_BACK))break;
                    }
                    if(id==Camera.getNumberOfCameras())throw new IOException();
                    camera=Camera.open(id);
                    int screen=getWindowManager().getDefaultDisplay().getRotation()*90;
                    rotation=(info.orientation+(face?screen:-screen)+360)%360;
                    camera.setDisplayOrientation(face?(360-rotation)%360:rotation);
                    Camera.Parameters p=camera.getParameters();
                    Camera.Size chosen=null;
                    for(Camera.Size s:p.getSupportedPictureSizes())
                        if(s.width<=2600&&(chosen==null||s.width>chosen.width))chosen=s;
                    if(chosen!=null)p.setPictureSize(chosen.width,chosen.height);
                    if(p.getSupportedFocusModes().contains("continuous-picture"))p.setFocusMode("continuous-picture");
                    camera.setParameters(p);camera.setPreviewDisplay(holder);camera.startPreview();capture.setEnabled(true);
                }catch(Exception e){error("Camera unavailable. Close other camera apps or try another device.");}
            }
            public void surfaceChanged(SurfaceHolder h,int f,int w,int l){}
            public void surfaceDestroyed(SurfaceHolder h){capture.setEnabled(false);}
        });
        capture.setOnClickListener(v->{
            capture.setEnabled(false);
            try{camera.takePicture(null,null,(raw,c)->{
                if(c!=camera)return;
                release();page("Processing on your phone…");
                int run=generation,angle=rotation,type=mode;
                worker.execute(()->process(raw,run,angle,type,face));
            });}catch(Exception e){error("Capture failed.");}
        });
    }
    void process(byte[] raw,int run,int angle,int type,boolean face){
        try{
            BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=1;opt.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(raw,0,raw.length,opt);opt.inJustDecodeBounds=false;
            while(opt.outWidth/opt.inSampleSize>2800)opt.inSampleSize*=2;
            Bitmap b=BitmapFactory.decodeByteArray(raw,0,raw.length,opt);
            Matrix m=new Matrix();m.postRotate(angle);
            Bitmap result=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);
            LocalDate birth=face?null:read(result,type);
            runOnUiThread(()->{
                if(run!=generation||isFinishing())return;
                if(face){selfie=result;compare();return;}
                doc=result;
                if(birth==null){error("No unambiguous date found. Centre the labelled date or the entire passport text strip and try again.");return;}
                page("Date read   /   Unverified");
                label("Read as "+birth+"  •  Check against the original",18);
                LocalDate now=LocalDate.now();
                String summary="";
                for(int a:new int[]{16,18,21})summary+=a+"+  "+(Document.meets(birth,a,now)?"Yes":"No")+"      ";
                label(summary,21);
                label(type==0?"Passport line checks passed. Century inferred. Authenticity, expiry and holder are unchecked.":"Text recognition only. No authenticity or holder check.",15);
                action("Compare with a selfie yourself",()->preview(true));
                action("Clear and return",this::menu);
            });
        }catch(Exception|LinkageError e){runOnUiThread(()->{if(run==generation)error("Reader unavailable on this device.");});}
        finally{java.util.Arrays.fill(raw,(byte)0);}
    }
    LocalDate read(Bitmap image,int type)throws Exception{
        File dir=new File(getNoBackupFilesDir(),"ocr/tessdata");dir.mkdirs();
        File data=new File(dir,"eng.traineddata");
        if(data.length()!=21876550L){
            try(InputStream in=getAssets().open("eng.traineddata");OutputStream out=new FileOutputStream(data)){
                byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            }
        }
        TessBaseAPI api=new TessBaseAPI();
        try{
            if(!api.init(dir.getParent(),"eng"))throw new IOException();
            api.setPageSegMode(6);
            if(type==0)api.setVariable("tessedit_char_whitelist","ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789<");
            api.setImage(image);
            return Document.date(api.getUTF8Text(),type,LocalDate.now());
        }finally{api.end();}
    }
    void compare(){
        page("Visual comparison only");
        label("Compare the portraits yourself. There is no automatic face match or liveness check.",16);
        LinearLayout row=new LinearLayout(this);panel.addView(row);
        for(Bitmap b:new Bitmap[]{doc,selfie}){
            ImageView v=new ImageView(this);v.setImageBitmap(b);
            row.addView(v,new LinearLayout.LayoutParams(0,getResources().getDisplayMetrics().heightPixels/2,1));
        }
        action("Clear both images",this::menu);
    }
}

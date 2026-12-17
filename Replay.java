package dev.framepill.lsp;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.TextView;
import de.robv.android.xposed.XposedHelpers;
import java.io.*;
import java.nio.*;
import java.util.*;

final class Replay {
    final Activity a;
    final WindowManager wm;
    final View decor;
    final Handler ui=new Handler(Looper.getMainLooper());
    HandlerThread worker;
    Handler io;
    MediaCodec encoder;
    Surface surface;
    Bitmap image;
    MediaFormat format;
    Buffer10 ring;
    TextView pill;
    SurfaceView game;
    int width,height,errors,draws;
    boolean saving,busy,missingCounter;
    volatile boolean closed;
    long unlock,lastSample,previous=-1,checkAt,retryAt;
    boolean rateReported;
    final Window.OnFrameMetricsAvailableListener listener=(window,frame,dropped)->draws+=1+dropped;

    Replay(Activity activity){
        a=activity;wm=a.getWindowManager();decor=a.getWindow().getDecorView();
    }
    void feedback(String msg){
        if(closed||pill==null)return;
        unlock=SystemClock.uptimeMillis()+1100;
        pill.setText(msg);
    }
    void fail(String message,Throwable e){
        if(closed)return;
        android.util.Log.e("FramePill",message,e);
        if(pill==null||!pill.isAttachedToWindow()){close();return;}
        stopCapture();
    }
    // ponytail: capture only the largest visible game surface. Separate HUD layers need a compositor.
    SurfaceView largest(View v){
        if(!v.isShown())return null;
        if(v instanceof SurfaceView && ((SurfaceView)v).getHolder().getSurface().isValid())return (SurfaceView)v;
        SurfaceView best=null;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                SurfaceView candidate=largest(g.getChildAt(i));
                if(candidate!=null && (best==null||candidate.getWidth()*candidate.getHeight()>best.getWidth()*best.getHeight()))best=candidate;
            }
        }
        return best;
    }
    void tick(){
        if(closed)return;
        try{
            Window win=a.getWindow();
            if(a.isFinishing()||a.isDestroyed()||(win.getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0){close();return;}
            if(!a.hasWindowFocus()||!decor.isAttachedToWindow()||!decor.isShown()){
                if(pill!=null)reset();
                ui.postDelayed(this::tick,250);return;
            }
            long now=SystemClock.uptimeMillis();
            if(now>=checkAt||pill==null){
                checkAt=now+500;
                SurfaceView candidate=largest(decor);
                View src=candidate==null?decor:candidate;
                if(game!=candidate||width!=src.getWidth()||height!=src.getHeight()){
                    reset(); game=candidate;width=src.getWidth();height=src.getHeight();
                }
                if(width<32||height<32){ui.postDelayed(this::tick,250);return;}
                if(pill==null){
                    overlay();pill.setText("缓冲中");
                    worker=new HandlerThread("FramePill-copy");worker.start();io=new Handler(worker.getLooper());
                    if(game==null)win.addOnFrameMetricsAvailableListener(listener,ui);
                    try{capture();}catch(Exception ex){fail("Encoder",ex);}
                }
                long counter=draws;
                if(game!=null){
                    counter=-1;
                    if(!missingCounter)try{
                        counter=((Number)XposedHelpers.callMethod(game.getHolder().getSurface(),"getNextFrameNumber")).longValue();
                    }catch(Throwable unavailable){missingCounter=true;}
                }
                int rate=Buffer10.fps(previous,counter,now-lastSample);
                if(!rateReported&&rate>0){
                    android.util.Log.i("FramePill","FPS "+rate);
                    rateReported=true;
                }
                previous=counter;lastSample=now;
                if(!saving&&now>=unlock)pill.setText((rate<0?"—":Integer.toString(rate))+" FPS");
            }
            if(encoder!=null&&!busy&&now>=retryAt){
                busy=true;
                Bitmap target=image;
                Surface output=surface;
                PixelCopy.OnPixelCopyFinishedListener result=code->{
                    boolean ok=false;
                    try{
                        if(!closed&&code==PixelCopy.SUCCESS){
                            Canvas c=output.lockHardwareCanvas();
                            try{c.drawBitmap(target,null,new Rect(0,0,c.getWidth(),c.getHeight()),null);}finally{output.unlockCanvasAndPost(c);}
                            ok=true;
                        }
                    }catch(RuntimeException e){android.util.Log.w("FramePill","Canvas",e);}
                    boolean copied=ok;
                    ui.post(()->{
                        if(image!=target||closed)return;
                        busy=false;
                        if(copied)errors=0;
                        else if(code==PixelCopy.ERROR_SOURCE_NO_DATA)retryAt=SystemClock.uptimeMillis()+200;
                        else if(++errors>=12)fail("PixelCopy "+code,null);
                    });
                };
                if(game==null)PixelCopy.request(win,target,result,io);
                else PixelCopy.request(game,target,result,io);
            }
            ui.postDelayed(this::tick,encoder==null?500:33);
        }catch(Throwable e){fail("Capture",e);if(!closed)ui.postDelayed(this::tick,500);}
    }
    void capture()throws Exception{
        double scale=Math.min(1,Math.min(720.0/Math.min(width,height),1600.0/Math.max(width,height)));
        int w=(int)(width*scale/16)*16,h=(int)(height*scale/16)*16;
        image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        MediaFormat f=MediaFormat.createVideoFormat("video/avc",w,h);
        f.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        f.setInteger(MediaFormat.KEY_BIT_RATE,5000000);f.setInteger(MediaFormat.KEY_FRAME_RATE,30);
        f.setFloat(MediaFormat.KEY_MAX_FPS_TO_ENCODER,30f);
        f.setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER,250000);
        f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
        ring=new Buffer10();
        encoder=MediaCodec.createEncoderByType("video/avc");
        encoder.setCallback(new MediaCodec.Callback(){
            public void onInputBufferAvailable(MediaCodec c,int i){}
            public void onError(MediaCodec c,MediaCodec.CodecException e){if(c==encoder)fail("视频编码失败",e);}
            public void onOutputFormatChanged(MediaCodec c,MediaFormat f){if(c==encoder)format=f;}
            public void onOutputBufferAvailable(MediaCodec c,int i,MediaCodec.BufferInfo info){
                if(c!=encoder)return;
                try{
                    if(info.size>0 && (info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                        byte[] bytes=new byte[info.size];c.getOutputBuffer(i).get(bytes);
                        if(ring.frames.isEmpty())android.util.Log.i("FramePill","first encoded frame");
                        ring.add(info.presentationTimeUs,(info.flags&MediaCodec.BUFFER_FLAG_KEY_FRAME)!=0,bytes);
                    }
                    c.releaseOutputBuffer(i,false);
                }catch(Exception e){fail("读取视频数据失败",e);}
            }
        },ui);
        encoder.configure(f,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);
        surface=encoder.createInputSurface();encoder.start();
    }
    int dp(int x){return Math.round(x*a.getResources().getDisplayMetrics().density);}
    void overlay(){
        pill=new TextView(a);
        pill.setGravity(Gravity.CENTER);pill.setTextColor(0xff71f6c2);pill.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,12);pill.setIncludeFontPadding(false);
        pill.setTypeface(Typeface.DEFAULT_BOLD);pill.setContentDescription("保存最近十秒");
        GradientDrawable bg=new GradientDrawable();bg.setColor(0xe6192026);bg.setCornerRadius(dp(20));bg.setStroke(dp(1),0x8052eab4);
        pill.setBackground(new android.graphics.drawable.InsetDrawable(bg,dp(4),dp(5),dp(4),dp(5)));
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(dp(78),dp(36),WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
        lp.token=decor.getWindowToken();lp.gravity=Gravity.TOP|Gravity.LEFT;lp.x=dp(18);lp.y=dp(72);
        pill.setOnClickListener(v->save());
        pill.setOnTouchListener(new View.OnTouchListener(){
            float x,y;int left,top;boolean drag;
            public boolean onTouch(View v,MotionEvent e){
                float dx=e.getRawX()-x,dy=e.getRawY()-y;
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:v.setAlpha(.6f);x=e.getRawX();y=e.getRawY();left=lp.x;top=lp.y;drag=false;break;
                    case MotionEvent.ACTION_MOVE:
                        if(Math.hypot(dx,dy)>dp(6))drag=true;
                        if(drag){lp.x=Math.max(0,left+(int)dx);lp.y=Math.max(0,top+(int)dy);wm.updateViewLayout(v,lp);}break;
                    case MotionEvent.ACTION_UP:v.setAlpha(1);if(!drag)v.performClick();break;
                    case MotionEvent.ACTION_CANCEL:v.setAlpha(1);break;
                }
                return true;
            }
        });
        lp.setTitle("FramePill FPS");
        wm.addView(pill,lp);
        android.util.Log.i("FramePill","panel "+width+"x"+height);
    }
    void save(){
        if(closed||pill==null||saving||SystemClock.uptimeMillis()<unlock)return;
        if(encoder==null){feedback("录制失败");return;}
        if(format==null||ring.frames.size()<2){feedback("缓冲中");return;}
        saving=true;pill.setText("保存中");pill.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        ArrayList<Buffer10.Frame> clip=new ArrayList<>(ring.frames);
        MediaFormat track=format;
        new Thread(()->{
            ContentResolver cr=a.getContentResolver();
            Uri uri=null;
            try{
                ContentValues v=new ContentValues();
                v.put("_display_name","Frame_"+System.currentTimeMillis()+".mp4");
                v.put("mime_type","video/mp4");v.put("relative_path","Movies/FramePill");v.put("is_pending",1);
                uri=cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,v);
                if(uri==null)throw new IOException("MediaStore");
                try(ParcelFileDescriptor fd=cr.openFileDescriptor(uri,"rw")){
                    MediaMuxer mux=new MediaMuxer(fd.getFileDescriptor(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
                    try{
                        int index=mux.addTrack(track);mux.start();
                        MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();
                        for(Buffer10.Frame frame:clip){
                            bi.set(0,frame.data.length,frame.us-clip.get(0).us,frame.key?MediaCodec.BUFFER_FLAG_KEY_FRAME:0);
                            mux.writeSampleData(index,ByteBuffer.wrap(frame.data),bi);
                        }
                        mux.stop();
                    }finally{mux.release();}
                }
                v.clear();v.put("is_pending",0);
                if(cr.update(uri,v,null,null)!=1)throw new IOException("Publish failed");
                ui.post(()->feedback("✓ 已保存"));
            }catch(Exception e){
                android.util.Log.e("FramePill","Save",e);
                ui.post(()->feedback("保存失败"));
                if(uri!=null)try{cr.delete(uri,null,null);}catch(Exception ignored){}
            }finally{ui.post(()->saving=false);}
        },"save").start();
    }

    void reset(){
        unlock=0;
        if(pill!=null){
            try{if(pill.isAttachedToWindow())wm.removeViewImmediate(pill);}catch(RuntimeException ignored){}
            if(game==null)try{a.getWindow().removeOnFrameMetricsAvailableListener(listener);}catch(RuntimeException ignored){}
        }
        pill=null;game=null;width=height=errors=0;previous=-1;busy=false;
        stopCapture();
    }
    void stopCapture(){
        image=null;format=null;ring=null;
        MediaCodec codec=encoder;Surface out=surface;encoder=null;surface=null;
        if(worker!=null){
            io.post(()->{
                try{if(codec!=null)codec.release();}catch(RuntimeException ignored){}
                if(out!=null)out.release();
            });
            worker.quitSafely();worker=null;
        }
    }
    void close(){closed=true;reset();}
}

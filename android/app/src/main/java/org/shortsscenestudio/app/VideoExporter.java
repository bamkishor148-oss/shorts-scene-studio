package org.shortsscenestudio.app;

import android.graphics.*;
import android.media.*;
import android.opengl.*;
import android.view.Surface;
import java.io.*;
import java.nio.*;
import java.util.List;

public final class VideoExporter {
    public interface Cancel { boolean cancelled(); }
    public interface Progress { void update(int percent); }
    private static final int FPS=30, EGL_RECORDABLE_ANDROID=0x3142;
    private VideoExporter(){}
    public static void export(List<ScenePlanner.Scene> scenes,int width,File target,Cancel cancel,Progress progress)throws Exception{
        if(scenes.isEmpty()||!(width==360||width==720||width==1080))throw new IllegalArgumentException("Invalid video settings.");
        int height=width*16/9,total=scenes.get(scenes.size()-1).endMs,frames=(int)Math.ceil(total*FPS/1000.0);
        MediaCodec codec=null;MediaMuxer muxer=null;Surface input=null;GL gl=null;Bitmap bitmap=null;Drain drain=null;boolean complete=false;
        try{
            MediaFormat format=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,width,height);
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
            format.setInteger(MediaFormat.KEY_BIT_RATE,width==1080?10_000_000:width==720?5_000_000:1_800_000);
            format.setInteger(MediaFormat.KEY_FRAME_RATE,FPS);format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
            codec=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
            codec.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);input=codec.createInputSurface();codec.start();
            muxer=new MediaMuxer(target.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);drain=new Drain(codec,muxer);
            gl=new GL(input,width,height);bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(bitmap);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            for(int i=0;i<frames;i++){
                if(cancel.cancelled())throw new InterruptedIOException("Cancelled");
                drain.read(false);
                SceneCanvas.drawFrame(canvas,width,height,scenes,(int)(i*1000L/FPS),paint);
                gl.frame(bitmap,i*1_000_000_000L/FPS);
                if(i%FPS==0)progress.update(i*100/frames);
            }
            codec.signalEndOfInputStream();drain.read(true);
            if(!drain.started)throw new IOException("Encoder returned no video track.");
            muxer.stop();drain.started=false;complete=true;progress.update(100);
        }finally{
            if(gl!=null)gl.close();if(bitmap!=null)bitmap.recycle();
            if(codec!=null){try{codec.stop();}catch(Exception ignored){}try{codec.release();}catch(Exception ignored){}}
            if(input!=null)input.release();
            if(muxer!=null){if(drain!=null&&drain.started)try{muxer.stop();}catch(Exception ignored){}try{muxer.release();}catch(Exception ignored){}}
            if(!complete)target.delete();
        }
    }
    private static final class Drain {
        final MediaCodec codec;final MediaMuxer muxer;final MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();boolean started;int track=-1;
        Drain(MediaCodec c,MediaMuxer m){codec=c;muxer=m;}
        void read(boolean eos)throws IOException{
            long deadline=android.os.SystemClock.elapsedRealtime()+30000;
            while(true){
                int id=codec.dequeueOutputBuffer(info,eos?10000:0);
                if(id==MediaCodec.INFO_TRY_AGAIN_LATER){if(!eos)return;if(android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException("Encoder timed out.");continue;}
                if(id==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){if(started)throw new IOException("Encoder format changed twice.");track=muxer.addTrack(codec.getOutputFormat());muxer.start();started=true;continue;}
                if(id<0)continue;
                boolean ended=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
                try{if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                    if(!started)throw new IOException("Missing output format.");ByteBuffer buf=codec.getOutputBuffer(id);if(buf==null)throw new IOException("Missing encoded buffer.");
                    buf.position(info.offset);buf.limit(info.offset+info.size);muxer.writeSampleData(track,buf,info);
                }}finally{codec.releaseOutputBuffer(id,false);}
                if(ended)return;
            }
        }
    }
    private static final class GL {
        EGLDisplay display=EGL14.EGL_NO_DISPLAY;EGLContext context=EGL14.EGL_NO_CONTEXT;EGLSurface surface=EGL14.EGL_NO_SURFACE;
        int program,texture,position,uv,width,height;FloatBuffer vertices;
        GL(Surface input,int w,int h)throws IOException{
            width=w;height=h;
            try{
                display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);int[] versions=new int[2];check(EGL14.eglInitialize(display,versions,0,versions,1),"initialize");
                int[] attrib={EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_ALPHA_SIZE,8,EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,EGL_RECORDABLE_ANDROID,1,EGL14.EGL_NONE};
                EGLConfig[] config=new EGLConfig[1];int[] count=new int[1];check(EGL14.eglChooseConfig(display,attrib,0,config,0,1,count,0)&&count[0]>0,"config");
                context=EGL14.eglCreateContext(display,config[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE},0);check(context!=EGL14.EGL_NO_CONTEXT,"context");
                surface=EGL14.eglCreateWindowSurface(display,config[0],input,new int[]{EGL14.EGL_NONE},0);check(surface!=EGL14.EGL_NO_SURFACE,"surface");
                check(EGL14.eglMakeCurrent(display,surface,surface,context),"makeCurrent");
                int v=shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 pos;attribute vec2 tex;varying vec2 coord;void main(){gl_Position=vec4(pos,0.0,1.0);coord=tex;}");
                int f=shader(GLES20.GL_FRAGMENT_SHADER,"precision mediump float;varying vec2 coord;uniform sampler2D image;void main(){gl_FragColor=texture2D(image,coord);}");
                program=GLES20.glCreateProgram();GLES20.glAttachShader(program,v);GLES20.glAttachShader(program,f);GLES20.glLinkProgram(program);int[] status=new int[1];GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,status,0);if(status[0]==0)throw new IOException(GLES20.glGetProgramInfoLog(program));GLES20.glDeleteShader(v);GLES20.glDeleteShader(f);
                GLES20.glUseProgram(program);position=GLES20.glGetAttribLocation(program,"pos");uv=GLES20.glGetAttribLocation(program,"tex");
                int[] names=new int[1];GLES20.glGenTextures(1,names,0);texture=names[0];GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
                GLES20.glUniform1i(GLES20.glGetUniformLocation(program,"image"),0);
                vertices=ByteBuffer.allocateDirect(16*4).order(ByteOrder.nativeOrder()).asFloatBuffer();vertices.put(new float[]{-1,-1,0,1,1,-1,1,1,-1,1,0,0,1,1,1,0});vertices.position(0);
                GLES20.glViewport(0,0,w,h);GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D,0,GLES20.GL_RGBA,w,h,0,GLES20.GL_RGBA,GLES20.GL_UNSIGNED_BYTE,null);
            }catch(IOException|RuntimeException e){close();throw e;}
        }
        static int shader(int type,String source)throws IOException{int s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,source);GLES20.glCompileShader(s);int[] ok=new int[1];GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0){String error=GLES20.glGetShaderInfoLog(s);GLES20.glDeleteShader(s);throw new IOException(error);}return s;}
        static void check(boolean value,String stage)throws IOException{if(!value)throw new IOException("EGL "+stage+" failed ("+EGL14.eglGetError()+").");}
        void frame(Bitmap bitmap,long timestamp)throws IOException{
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D,0,0,0,bitmap);
            vertices.position(0);GLES20.glEnableVertexAttribArray(position);GLES20.glVertexAttribPointer(position,2,GLES20.GL_FLOAT,false,16,vertices);
            vertices.position(2);GLES20.glEnableVertexAttribArray(uv);GLES20.glVertexAttribPointer(uv,2,GLES20.GL_FLOAT,false,16,vertices);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);int error=GLES20.glGetError();if(error!=GLES20.GL_NO_ERROR)throw new IOException("OpenGL error: "+error);
            check(EGLExt.eglPresentationTimeANDROID(display,surface,timestamp),"presentation");check(EGL14.eglSwapBuffers(display,surface),"swap");
        }
        void close(){if(display==EGL14.EGL_NO_DISPLAY)return;if(context!=EGL14.EGL_NO_CONTEXT&&surface!=EGL14.EGL_NO_SURFACE&&EGL14.eglMakeCurrent(display,surface,surface,context)){if(texture!=0)GLES20.glDeleteTextures(1,new int[]{texture},0);if(program!=0)GLES20.glDeleteProgram(program);}
            EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);EGL14.eglReleaseThread();EGL14.eglTerminate(display);}
    }
}

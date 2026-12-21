"""Verify that only the chat header samples blurred messages."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatInputFadeTest(unittest.TestCase):
    def test_sharp_wallpaper_with_and_without_header_dimming(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
        methods = method(source, 'private void setupChatFade()') + method(source, 'private void captureFadeBlur()')
        run_java(self, 'InputFade', r'''
public class InputFade {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static class Build {
        static class VERSION { static int SDK_INT=36; }
        static class VERSION_CODES { static int TIRAMISU=33; }
    }
    static class NekoConfig {
        static int blurredFadePixelation=3, blurredFadeBlurStrength=15, blurredFadeDimStrength=40;
        static int progressiveFadeBlurMaxRadius=20, progressiveFadeBlurSamples=8;
    }
    static class AndroidUtilities { static float dpf2(float n){return n;} }
    static class SystemClock { static long uptimeMillis(){return 1;} }
    static class Theme { static int key_chat_wallpaper; }
    static class Color { static int alpha(int c){return 255;} }
    static class ColorUtils { static int setAlphaComponent(int c,int a){return c;} }
    static class Canvas {
        boolean wallpaper, particles, messages;
        void drawColor(int c){}
    }
    static class GlassSource {
        GlassSource underSource;
        int records,w,h,scale=1;
        boolean filtered;
        Canvas canvas;
        boolean inRecording(){return false;}
        boolean needUpdateDisplayList(int x,int y){return canvas==null || w!=x || h!=y;}
        Canvas beginRecording(int x,int y){records++;w=x;h=y;return canvas=new Canvas();}
        void endRecording(){} void invalidateDisplayListForDrawables(){}
        void setUnderSource(GlassSource s){underSource=s;}
        void setPixelation(int p){scale=p;}
        void setPlainBlur(float r){filtered=true;}
        void setProgressiveBlur(float r,int w,int h,float top,float bottom,int samples){
            check(top>0 && bottom==0);filtered=true;
        }
    }
    static class GlassSourceRenderNode {
        static int headerCaptureHeight(int h,int top,float r,int p){return 200;}
    }
    static class Fade {
        Object top,bottom;
        void setup(Object stock){top=bottom=stock;}
        void setup(Object header,Object dim,Object colors,Object input){top=header;bottom=input;}
        void setOpaqueFadeTop(boolean b){} void setDimTop(int n){} void setDimColor(int n){}
        void setFadeHeightTop(int h,boolean b){} void setFadeHeightBottom(int h,boolean b){check(b);}
        int getFadeZoneTop(){return 120;} int getTopCaptureEdge(){return 120;} void invalidate(){}
    }
    static class Content {
        int h=800;
        int getWidth(){return 360;} int getHeight(){return h;}
        void drawWallpaperForFade(Canvas c,boolean overlays){c.wallpaper=true;c.particles=overlays;}
        void drawWallpaperParticlesForFade(Canvas c){c.particles=true;}
        void drawList(Canvas c,Object rect){c.messages=true;}
        void set(int l,int t,int w,int h){}
    }
    Fade chatActivityFadeView=new Fade();
    Content contentView=new Content(),fadeBlurCaptureRect=new Content();
    GlassSource fadeBlurSource=new GlassSource(),fadeWallpaperSource=new GlassSource(),navbarContentSourceWallpaper=new GlassSource();
    Object fadeBlurFactory=new Object(),dimWallpaperDrawableFactory=new Object(),navbarContentDrawableFactory=new Object();
    int CHAT_FADE_FALLOFF_DP=30,fadeWallpaperWidth,fadeWallpaperHeight,fadeBlurSnapshotWidth,fadeBlurSnapshotHeight;
    boolean fadeBlurStockApplied,progressiveChatFadeApplied,fadeBlurCapturePending,fadeWallpaperDirty=true,dim,moving;
    float lastFadeBlurSidebarOffset;
    long lastFadeBlurUpdateTime;
    int dp(int n){return n;} int getThemedColor(int key){return 0;} float getTopicsPanelPush(){return 0;}
    boolean isChatFadeDimmingEnabled(){return dim;}
    boolean shouldReuseNavigationFadeSnapshot(int w,int h){return moving;}
    void syncFadeBlurEnabledState(){}
    METHODS
    void test(boolean dimming,boolean progressive){
        dim=dimming;progressiveChatFadeApplied=progressive;
        setupChatFade();captureFadeBlur();
        check(chatActivityFadeView.top==fadeBlurFactory && chatActivityFadeView.bottom==dimWallpaperDrawableFactory);
        GlassSource bottom=fadeWallpaperSource;
        check(bottom.canvas.wallpaper && !bottom.canvas.messages && !bottom.canvas.particles);
        check(bottom.w==360 && bottom.h==800 && bottom.scale==1 && !bottom.filtered);
        check(fadeBlurSource.filtered && fadeBlurSource.canvas.messages && fadeBlurSource.h==200);
        captureFadeBlur();check(bottom.records==1);
        fadeWallpaperDirty=true;captureFadeBlur();check(bottom.records==2);
        contentView.h=640;captureFadeBlur();check(bottom.records==3 && bottom.h==640);
        moving=true;bottom.canvas=null;captureFadeBlur();check(bottom.records==4);
        fadeBlurStockApplied=true;setupChatFade();captureFadeBlur();
        check(chatActivityFadeView.bottom==navbarContentDrawableFactory && bottom.records==4);
    }
    public static void main(String[] args){
        for(boolean d:new boolean[]{false,true}) for(boolean p:new boolean[]{false,true}) new InputFade().test(d,p);
    }
}
'''.replace('METHODS', methods))

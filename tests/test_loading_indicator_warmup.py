import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class LoadingIndicatorWarmupTest(unittest.TestCase):
    def test_first_draw_does_not_wait_for_geometry(self):
        source = (ROOT / 'org/telegram/ui/Components/CircularProgressDrawable.java').read_text(encoding='utf-8')
        warmup = method(source, 'public static synchronized void prewarmLoadingIndicator(')
        warmup = warmup.replace('org.telegram.messenger.Utilities', 'Utilities').replace('org.telegram.messenger.FileLog', 'FileLog')
        warmup = warmup.replace('com.google.android.material.R.style.Theme_Material3_DayNight', '1')
        create = method(source, 'private LoadingIndicatorDrawable getOrCreateLoadingIndicatorDrawable(')
        entry = create[:create.index('        Context context = resolveContext();')]
        run_java(self, 'IndicatorWarmupHarness', r'''
public class IndicatorWarmupHarness {
 static class Context {}
 static class ContextThemeWrapper extends Context {ContextThemeWrapper(Context c,int theme){}}
 static class ApplicationLoader {static Context applicationContext=new Context();}
 static class FileLog {static int errors;static void e(Throwable t){errors++;}}
 static class Utilities {static Queue globalQueue=new Queue();}
 static class Queue {Runnable job;int queued;void postRunnable(Runnable r){job=r;queued++;}}
 static class LoadingIndicatorSpecHelper {
  static int geometryBuilds;static boolean fail;
  static void warmUpShapes(Context c){geometryBuilds++;if(fail)throw new IllegalStateException();}
 }
 static class LoadingIndicatorDrawable {}
 static boolean loadingIndicatorWarmupStarted;static volatile boolean loadingIndicatorShapesReady;
 LoadingIndicatorDrawable loadingIndicatorDrawable;
 WARMUP
 ENTRY
  return loadingIndicatorDrawable=new LoadingIndicatorDrawable();
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  IndicatorWarmupHarness drawable=new IndicatorWarmupHarness();
  for(int draw=0;draw<100;draw++)check(drawable.getOrCreateLoadingIndicatorDrawable()==null);
  check(Utilities.globalQueue.queued==1 && LoadingIndicatorSpecHelper.geometryBuilds==0);
  Utilities.globalQueue.job.run();
  check(loadingIndicatorShapesReady && LoadingIndicatorSpecHelper.geometryBuilds==1);
  LoadingIndicatorDrawable ready=drawable.getOrCreateLoadingIndicatorDrawable();check(ready!=null);
  check(drawable.getOrCreateLoadingIndicatorDrawable()==ready);
  loadingIndicatorWarmupStarted=false;loadingIndicatorShapesReady=false;
  LoadingIndicatorSpecHelper.fail=true;
  prewarmLoadingIndicator();Utilities.globalQueue.job.run();
  check(!loadingIndicatorShapesReady && FileLog.errors==1);
  check(new IndicatorWarmupHarness().getOrCreateLoadingIndicatorDrawable()==null);
  check(Utilities.globalQueue.queued==2);
 }
}
'''.replace('WARMUP', warmup).replace('ENTRY', entry))


if __name__ == '__main__':
    unittest.main()

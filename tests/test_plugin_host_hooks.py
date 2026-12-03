"""Exercise managed plugin interception, including scoped notification mutations."""
import re
import unittest

from test_glass_blur import ROOT
from test_glass_chat_refresh import run_java


class PluginHostHooksTest(unittest.TestCase):
    def test_interception_lifecycle_and_notification_restore(self):
        source = (ROOT / 'zxc/iconic/xenon/plugins/PluginMethodHooks.java').read_text()
        source = re.sub(r'^(?:package|import) .*;\n', '', source, flags=re.M)
        source = source.replace('public final class PluginMethodHooks', 'static final class PluginMethodHooks')
        plugin = (ROOT.parents[3] / 'ayu_history_fixed.xplugin').read_text(encoding='utf-8')
        methods = re.findall(r'xenon.hookMethod\("([^"]+)", "([^"]+)"', plugin)
        assertions = '\n'.join(f'check(H.supports("{cls}","{method}"));' for cls, method in methods)
        self.assertEqual(len(methods), 6)
        run_java(self, 'HostHooksHarness', r'''
import java.util.concurrent.*;
import java.util.function.*;
public class HostHooksHarness {
    SOURCE
    static class H extends Object {} // Calls below use the production class.
    static void check(boolean ok) { if(!ok) throw new AssertionError("Plugin hook contract broken"); }
    public static void main(String[] args) {
        ASSERTIONS
        String key="org.telegram.ui.ChatActivity#didReceivedNotification3";
        Object receiver=new Object(),old=new Object(),replacement=new Object();
        Object[] payload={old},arguments={1,0,payload};
        int[] before={0},after={0},original={0};
        Runnable remove=PluginMethodHooks.add("history",key,new PluginMethodHooks.Callback() {
            public Object before(Object self,Object[] a) {
                check(self==receiver && a==arguments && ((Object[])a[2])[0]==old);
                payload[0]=replacement;before[0]++;return PluginMethodHooks.UNCHANGED;
            }
            public Object after(Object self,Object result) {
                check(payload[0]==replacement);payload[0]=old;after[0]++;return PluginMethodHooks.UNCHANGED;
            }
        });
        check(PluginMethodHooks.hasHooks(key));
        Object result=PluginMethodHooks.invoke(key,receiver,arguments,()->{
            check(payload[0]==replacement);original[0]++;return Boolean.FALSE;
        });
        check(result==Boolean.FALSE && payload[0]==old && before[0]==1 && after[0]==1);
        try { PluginMethodHooks.invoke(key,receiver,arguments,()->{throw new IllegalStateException("host failure");}); }
        catch(IllegalStateException expected) {}
        check(payload[0]==old && after[0]==2);
        remove.run();check(!PluginMethodHooks.hasHooks(key));
        PluginMethodHooks.add("history",key,new PluginMethodHooks.Callback() {
            public Object before(Object self,Object[] a) { return Boolean.TRUE; }
            public Object after(Object self,Object r) { return PluginMethodHooks.UNCHANGED; }
        });
        check(PluginMethodHooks.invoke(key,receiver,arguments,()->{throw new AssertionError("Consumed call ran");})==Boolean.TRUE);
        PluginMethodHooks.removeOwner("history");check(!PluginMethodHooks.hasHooks(key));
        check(PluginMethodHooks.invoke(key,receiver,arguments,()->42).equals(42));
        PluginMethodHooks.add("a",key,new PluginMethodHooks.Callback() {
            public Object before(Object self,Object[] a) { return PluginMethodHooks.UNCHANGED; }
            public Object after(Object self,Object r) { return "after"; }
        });
        check(PluginMethodHooks.invoke(key,receiver,arguments,()->"before").equals("after"));
        PluginMethodHooks.clear();check(!PluginMethodHooks.hasHooks(key));
    }
}
'''.replace('SOURCE', source).replace('ASSERTIONS', assertions.replace('H.supports', 'PluginMethodHooks.supports')))


if __name__ == '__main__':
    unittest.main()

"""Use the real LuaJ VM to verify screen return values and lazy archive rows."""
import json
import os
import re
import subprocess
import tempfile
import unittest
from pathlib import Path

from test_glass_blur import ROOT, method

LUAJ = os.environ.get('XENON_LUAJ_JAR', '')


@unittest.skipUnless(LUAJ and Path(LUAJ).is_file(), 'Set XENON_LUAJ_JAR to the build LuaJ dependency')
class PluginArchiveScreenTest(unittest.TestCase):
    def run_lua_java(self, source):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'ArchiveHarness.java'
            path.write_text(source, encoding='utf-8')
            result = subprocess.run(['java', '-m', 'jdk.compiler/com.sun.tools.javac.Main', '-cp', LUAJ, str(path)], capture_output=True, text=True)
            self.assertEqual(0, result.returncode, result.stderr)
            result = subprocess.run(['java', '-cp', directory + os.pathsep + LUAJ, 'ArchiveHarness'], capture_output=True, text=True)
            self.assertEqual(0, result.returncode, result.stderr)

    def test_create_view_return_error_and_runtime_generation(self):
        source = (ROOT / 'zxc/iconic/xenon/plugins/PluginScreenActivity.java').read_text()
        methods = '\n'.join(method(source, signature) for signature in (
            'private LuaValue call(', 'private LuaValue self()', 'public View createView('))
        self.run_lua_java(r'''
import org.luaj.vm2.*;
import org.luaj.vm2.lib.*;
import org.luaj.vm2.lib.jse.*;
public class ArchiveHarness {
    public static class Context {}
    public static class View {}
    public static class ScrollView extends View {}
    public static class TextView extends View { String text;TextView(Context c){}void setText(String s){text=s;}void setTextColor(int c){} }
    static class R {static class drawable {static int ic_ab_back;}}
    static class Theme {static int key_windowBackgroundWhiteBlackText;static int getColor(int c){return c;}}
    static class ActionBar {
        static class ActionBarMenuOnItemClick {public void onItemClick(int id){}}
        void setBackButtonImage(int n){}void setAllowOverlayTitle(boolean b){}void setTitle(String s){}void setSubtitle(String s){}
        ActionBar createMenu(){return this;}void addItem(int n,Object icon){}void setActionBarMenuOnItemClick(ActionBarMenuOnItemClick c){}
    }
    static class PluginApi {static Object getIconDrawable(String s){return null;}}
    static class PluginManager {
        static Object current=new Object();static boolean permitted=true;static int quarantined;
        static int SCOPE_UI=1,SCOPE_JAVA=2;
        static boolean isRuntimeCurrent(String owner,Object runtime){return runtime==current;}
        static boolean hasScope(String owner,int scope){return permitted;}
        static void markHookStart(String s){}static void markHookEnd(){}
        static Varargs invokeCallback(String owner,LuaValue callback,Varargs args){return callback.invoke(args);}
        static PluginManager getInstance(){return new PluginManager();}
        void quarantineFile(String owner,String context,Throwable error){quarantined++;}
    }
    static class Screen {
        String owner="history",failureMessage;boolean failed;
        Object runtime=PluginManager.current;
        LuaTable options=new LuaTable();ActionBar actionBar=new ActionBar();View fragmentView;
        boolean onBackPressed(boolean invoked){return true;}void finishFragment(){}
        METHODS
    }
    static void check(boolean ok){if(!ok)throw new AssertionError("Plugin screen contract broken");}
    public static void main(String[] args) {
        Context context=new Context();ScrollView expected=new ScrollView();Screen s=new Screen();
        s.options.set("createView",new VarArgFunction(){public Varargs invoke(Varargs a){
            check(a.arg1().touserdata()==context&&a.arg(2).touserdata()==s);return CoerceJavaToLua.coerce(expected);
        }});
        check(s.createView(context)==expected);
        Screen broken=new Screen();broken.options.set("createView",new VarArgFunction(){public Varargs invoke(Varargs a){throw new LuaError("archive read failed");}});
        TextView error=(TextView)broken.createView(context);
        check(broken.failed&&error.text.contains("archive read failed")&&PluginManager.quarantined==1);
        PluginManager.current=new Object();check(s.call(s.options,"createView").isnil());
        PluginManager.current=s.runtime;PluginManager.permitted=false;check(s.call(s.options,"createView").isnil());
    }
}
'''.replace('METHODS', methods))

    def test_large_archive_does_not_decode_inside_create_view(self):
        plugin = ROOT.parents[3] / 'ayu_history_fixed.xplugin'
        source = plugin.read_text(encoding='utf-8')
        view = source[source.index('view_deleted = function'):source.index('\nlocal function browse_all()')]
        script = r'''
local decoded, opened = 0, nil
local files = {}
for i=1,6000 do local id=i; files[i]={getName=function() return tostring(id)..'.tl' end} end
local directory={listFiles=function() return files end}
local function root() return directory end
local function edit_root() return directory end
local function report(err) error(err) end
local function open_in_chat() end
local function decode(file)
    decoded=decoded+1
    return {id=tonumber(file.name:match('^(%d+)')),date=123,edit_date=0,message='msg'..file.name:match('^(%d+)')}
end
local Theme={key_windowBackgroundWhite=1,key_windowBackgroundWhiteBlackText=2,key_windowBackgroundWhiteGrayText=3,getColor=function() return -1 end}
luajava={bindClass=function(name)
    if name=='org.telegram.messenger.MessagesController' then return {getInstance=function() return {} end} end
    return Theme
end,newInstance=function(name,...)
    local a={...}
    if name=='java.io.File' then return {name=a[2]} end
    if name=='java.util.Date' then return {} end
    if name=='java.text.SimpleDateFormat' then return {format=function() return 'DATE' end} end
    if name=='org.telegram.messenger.MessageObject' then
        return {messageOwner=a[2],getFromChatId=function() return 0 end,getId=function(self) return self.messageOwner.id end}
    end
    local v={children={},setOrientation=function()end,setPadding=function()end,setBackgroundColor=function()end,
        setTextSize=function()end,setTextColor=function()end,setText=function(self,text) self.text=text end,
        addView=function(self,child) table.insert(self.children,child) end,getChildAt=function(self,i)return self.children[i+1] end}
    return v
end}
xenon={openScreen=function(options) opened=options end}
VIEW
view_deleted(0,42)
local callbacks
local context={getResources=function()return {getDisplayMetrics=function()return {density=1}end}end}
local result={isView=true}
local screen={createList=function(self,c,options)callbacks=options;return result end}
assert(opened.createView(context,screen)==result)
assert(decoded==0 and callbacks.getCount()==6000)
local row=callbacks.createView(context)
callbacks.bindView(row,0);assert(decoded==1 and row:getChildAt(2).text=='msg6000')
callbacks.bindView(row,1);assert(decoded==2 and row:getChildAt(2).text=='msg5999')
files={};view_deleted(0,42);opened.createView(context,screen)
assert(callbacks.getCount()==1);callbacks.bindView(row,0)
assert(decoded==2 and row:getChildAt(2).text:find('No archived'))
'''.replace('VIEW', view)
        self.run_lua_java('''
import org.luaj.vm2.*;
import org.luaj.vm2.lib.jse.*;
public class ArchiveHarness {
    public static void main(String[] args) {
        Globals globals=JsePlatform.standardGlobals();
        globals.load(PLUGIN, "ayu_history_fixed.xplugin");
        globals.load(SCRIPT, "archive_test").call();
    }
}
'''.replace('PLUGIN', json.dumps(source, ensure_ascii=True)).replace('SCRIPT', json.dumps(script, ensure_ascii=True)))


if __name__ == '__main__':
    unittest.main()

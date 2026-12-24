package dz.a54;
import android.content.res.Resources;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.ConcurrentHashMap;
import static java.nio.charset.StandardCharsets.UTF_8;
public final class Probe implements IXposedHookLoadPackage {
 final ConcurrentHashMap<String,String> last=new ConcurrentHashMap<>();
 public void handleLoadPackage(XC_LoadPackage.LoadPackageParam l){
 if(!"com.sec.imsservice".equals(l.packageName))return;
 for(String name:new String[]{"isImsEnabled","isVoLteEnabled"})try{
 XposedHelpers.findAndHookMethod("com.sec.internal.ims.settings.ImsServiceSwitch",l.classLoader,name,new XC_MethodHook(){
 protected void afterHookedMethod(MethodHookParam p){
 if(p.hasThrowable())return;
 String k=XposedHelpers.getIntField(p.thisObject,"mPhoneId")+":"+name;
 String v=String.valueOf(p.getResult());
 if(!v.equals(last.put(k,v)))XposedBridge.log("A54IMS "+k+"="+v);
 }});
 }catch(Throwable e){XposedBridge.log("A54IMS missing "+name);}
 XposedBridge.hookAllMethods(Resources.class,"openRawResource",new XC_MethodHook(){
 protected void afterHookedMethod(MethodHookParam p)throws Throwable{
 if(p.args.length!=2||p.hasThrowable()||!(p.getResult() instanceof InputStream))return;
 Resources r=(Resources)p.thisObject;
 String key=r.getResourceName((Integer)p.args[0]);
 String expected;
 if(key.equals("com.sec.imsservice:raw/imsswitch"))expected="2e17f6f3a68cbc2c8aa187e8bfda5c1ff69adb7c4e9bd7cdf3a1ddf89fe2774d";
 else if(key.equals("com.sec.imsservice:raw/imsswitch_open"))expected="ee1421754b8e8968f41146b8eda8a1764c7f65ddbe5a83b99db7c6a71625151b";
 else return;
 byte[] data;
 InputStream original=(InputStream)p.getResult();
 if(!original.markSupported())return;
 original.mark(1048576);
 try{data=original.readAllBytes();}finally{original.reset();}
 StringBuilder hash=new StringBuilder();
 for(byte b:MessageDigest.getInstance("SHA-256").digest(data))hash.append(String.format("%02x",b&255));
 if(!expected.equals(hash.toString())){XposedBridge.log("A54IMS stock mismatch "+key);return;}
 String src=new String(data,UTF_8), marker="\"imsswitch\": [";
 if(!src.contains(marker))return;
 String out=src.replace(marker,marker+"{\"mnoname\":\"Djezzy_DZ\",\"enableIms\":true,\"enableServiceVolte\":true},");
 InputStream old=(InputStream)p.getResult();
 p.setResult(new ByteArrayInputStream(out.getBytes(UTF_8)));
 XposedBridge.log("A54IMS patched "+key);
 try{old.close();}catch(IOException ignored){}
 }});
 }
}
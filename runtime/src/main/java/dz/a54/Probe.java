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
 for(String spec:new String[]{"ims.settings.ImsServiceSwitchBase:isImsEnabled,isVoLteEnabled","ims.settings.ImsServiceSwitchEur:isImsEnabled,isVoLteEnabled","helper.DmConfigHelper:getImsSwitchValue","ims.settings.ImsSettingsProvider:query"})try{
 String[] parts=spec.split(":");
 Class<?> c=XposedHelpers.findClass("com.sec.internal."+parts[0],l.classLoader);
 for(String method:parts[1].split(",")){
 int n=XposedBridge.hookAllMethods(c,method,new XC_MethodHook(){
 protected void afterHookedMethod(MethodHookParam p){
 Object value=p.getResult();
 String key=parts[0]+"."+method;
 if(method.equals("getImsSwitchValue"))for(Object a:p.args)if(a instanceof String&&((String)a).matches("(?i)ims|volte|mmtel|enableims|enableservicevolte"))key+=":"+a;
 String state=p.hasThrowable()?"exception":value instanceof Boolean||value instanceof Integer?String.valueOf(value):"called";
 if(last.putIfAbsent(key+state,"1")==null){
 StringBuilder trace=new StringBuilder();
 for(StackTraceElement f:Thread.currentThread().getStackTrace())if(f.getClassName().startsWith("com.sec.internal.")&&trace.length()<620)trace.append(" ").append(f.getClassName()).append(".").append(f.getMethodName());
 XposedBridge.log("A54IMS "+key+"="+state+trace);}
 } }).size();
 XposedBridge.log("A54IMS "+parts[0]+"."+method+" hooks="+n);}
 }catch(Throwable e){XposedBridge.log("A54IMS unavailable "+spec);}
 final ThreadLocal<Boolean> eligible=new ThreadLocal<>();
 try{
 Class<?> gov=XposedHelpers.findClass("com.sec.internal.ims.core.RegistrationGovernorBase",l.classLoader);
 int count=XposedBridge.hookAllMethods(gov,"filterService",new XC_MethodHook(){
 protected void beforeHookedMethod(MethodHookParam p){
 p.setObjectExtra("prior",eligible.get());eligible.remove();
 try{
 XposedBridge.log("A54IMS governor "+p.thisObject.getClass().getName());
 Object task=XposedHelpers.getObjectField(p.thisObject,"mTask");
 Object profile=XposedHelpers.callMethod(task,"getProfile");
 XposedBridge.log("A54IMS slot0="+Integer.valueOf(0).equals(XposedHelpers.callMethod(task,"getPhoneId"))+" emergency="+XposedHelpers.callMethod(profile,"hasEmergencySupport")+" profileMatch="+"Djezzy Algeria VoLTE".equals(XposedHelpers.callMethod(profile,"getName")));
 if(!Integer.valueOf(0).equals(XposedHelpers.callMethod(task,"getPhoneId"))||
 !Boolean.FALSE.equals(XposedHelpers.callMethod(profile,"hasEmergencySupport"))||
 !"Djezzy Algeria VoLTE".equals(XposedHelpers.callMethod(profile,"getName")))return;
 android.app.Application app=(android.app.Application)XposedHelpers.callStaticMethod(XposedHelpers.findClass("android.app.ActivityThread",null),"currentApplication");
 android.telephony.SubscriptionInfo info=app.getSystemService(android.telephony.SubscriptionManager.class).getActiveSubscriptionInfoForSimSlotIndex(0);
 if(info==null||info.getSubscriptionId()<0){XposedBridge.log("A54IMS no subscription");return;}
 android.telephony.TelephonyManager tm=app.getSystemService(android.telephony.TelephonyManager.class).createForSubscriptionId(info.getSubscriptionId());
 XposedBridge.log("A54IMS simMatch="+"60302".equals(tm.getSimOperator())+" networkMatch="+"60302".equals(tm.getNetworkOperator())+" roaming="+tm.isNetworkRoaming());
 if("60302".equals(tm.getSimOperator())&&"60302".equals(tm.getNetworkOperator())&&!tm.isNetworkRoaming()){
 eligible.set(true);XposedBridge.log("A54IMS Djezzy filter entered");
 }
 }catch(Throwable e){XposedBridge.log("A54IMS guard skipped "+e.getClass().getSimpleName());}
 }
 protected void afterHookedMethod(MethodHookParam p){
 boolean active=Boolean.TRUE.equals(eligible.get());
 if(Boolean.TRUE.equals(p.getObjectExtra("prior")))eligible.set(true);else eligible.remove();
 if(active&&p.getResult() instanceof java.util.Set)XposedBridge.log("A54IMS filter mmtel="+((java.util.Set<?>)p.getResult()).contains("mmtel"));
 }
 }).size();
 XposedBridge.log("A54IMS v2.4 filters="+count);
 }catch(Throwable e){XposedBridge.log("A54IMS filter unavailable");}
 for(String name:new String[]{"isImsEnabled","isVoLteEnabled"})try{
 XposedHelpers.findAndHookMethod("com.sec.internal.ims.settings.ImsServiceSwitch",l.classLoader,name,new XC_MethodHook(){
 protected void afterHookedMethod(MethodHookParam p){
 if(p.hasThrowable())return;
 String k=XposedHelpers.getIntField(p.thisObject,"mPhoneId")+":"+name;
 String v=String.valueOf(p.getResult());
 if(k.startsWith("0:")&&Boolean.TRUE.equals(eligible.get())&&Boolean.FALSE.equals(p.getResult())){
 p.setResult(true);v="false->true";
 }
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
 else if(key.equals("com.sec.imsservice:raw/globalsettings"))expected="d79a9d5420e80cfadbf0a671eb2784f6400219dd034909728ab90542193beed5";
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
 String out;
 if(key.endsWith(":raw/globalsettings")){
 org.json.JSONObject root=new org.json.JSONObject(src);
 org.json.JSONArray rows=root.getJSONArray("globalsetting");
 int hits=0;
 for(int i=0;i<rows.length();i++){
 org.json.JSONObject row=rows.getJSONObject(i);
 if("Djezzy_DZ".equals(row.optString("mnoname"))){row.put("use_mss_by_pdn",true);hits++;}
 }
 if(hits!=1)return;
 out=root.toString();
 }else{
 if(!src.contains(marker))return;
 out=src.replace(marker,marker+"{\"mnoname\":\"Djezzy_DZ\",\"enableIms\":true,\"enableServiceVolte\":true},");
 }
 InputStream old=(InputStream)p.getResult();
 p.setResult(new ByteArrayInputStream(out.getBytes(UTF_8)));
 XposedBridge.log("A54IMS patched "+key);
 try{old.close();}catch(IOException ignored){}
 }});
 }
}
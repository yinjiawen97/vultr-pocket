package com.yjw.vultr;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.*;
import org.json.JSONObject;
final class SubscriptionActions {
 static Intent intent(String url,String target){SubscriptionLinks.clientName(target);return new Intent(Intent.ACTION_VIEW,Uri.parse(SubscriptionLinks.flclash(url))).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);}
 static boolean accepts(MainActivity a,String url,String target){android.content.pm.ResolveInfo found=a.getPackageManager().resolveActivity(intent(url,target),android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);return found!=null&&found.activityInfo!=null&&found.activityInfo.exported&&target.equals(found.activityInfo.packageName);}
 static void missing(MainActivity a,JSONObject r){new AlertDialog.Builder(a).setTitle("未找到可接收导入的 FlClash").setMessage("支持 GitHub 官方版和 SumCheung 版。请安装支持订阅导入的客户端，或复制订阅地址手动添加。").setNegativeButton("取消",null).setPositiveButton("复制订阅地址",(d,w)->a.copySubscription(r)).show();}
 static void launch(MainActivity a,JSONObject r,String target){try{a.startActivity(intent(r.getString("url"),target));}catch(ActivityNotFoundException e){missing(a,r);}catch(Exception e){a.message("无法打开所选客户端，请核验订阅或复制地址手动添加。");}}
 static void flclash(MainActivity a,JSONObject r){
  try{if(Core.inactive(r.optString("phase")))throw new IllegalArgumentException("实例记录已失效，请先检查服务器。");String url=SubscriptionLinks.valid(r.getString("url"));String[] packages=SubscriptionLinks.clientPackages();String[] targets=SubscriptionLinks.clients(accepts(a,url,packages[0]),accepts(a,url,packages[1]));
   if(targets.length==0){missing(a,r);return;}if(targets.length==1){launch(a,r,targets[0]);return;}
   String[] labels=new String[targets.length];for(int i=0;i<targets.length;i++)labels[i]=SubscriptionLinks.clientName(targets[i])+"\n"+targets[i];new AlertDialog.Builder(a).setTitle("选择要导入的 FlClash").setItems(labels,(d,index)->launch(a,r,targets[index])).setNegativeButton("取消",null).show();
  }catch(Exception e){a.message("无法打开导入，请先核验订阅，或复制订阅地址手动添加。");}
 }
 static void desktop(MainActivity a,JSONObject r){new AlertDialog.Builder(a).setTitle("用于电脑上的 Clash Verge").setItems(new String[]{"复制订阅地址（电脑端粘贴）","分享订阅地址到电脑","复制 Clash Verge 专用导入链接"},(dialog,index)->{
  try{String url=SubscriptionLinks.valid(r.getString("url"));if(index==0)a.copySubscription(r);else if(index==1){shareText(a,url,r.optString("label","Vultr 订阅"),"选择你自己的跨设备传输工具");}else copy(a,SubscriptionLinks.verge(url,r.optString("label","Vultr 订阅")),"Clash Verge 导入链接已复制，在电脑端打开使用。");}
  catch(Exception e){a.message("无法生成分享内容，请先核验订阅地址。");}
 }).setNegativeButton("取消",null).show();}
 static void shadowrocket(MainActivity a,JSONObject r){
  if(Core.inactive(r.optString("phase"))){a.message("实例记录已失效，请先检查服务器。");return;}
  String label=r.optString("label","Vultr 订阅");
  new AlertDialog.Builder(a).setTitle("用于小火箭 Shadowrocket").setItems(new String[]{
   "显示节点二维码（小火箭扫码）",
   "复制小火箭节点链接（ss://）",
   "显示订阅二维码（小火箭扫码）",
   "复制小火箭订阅导入链接",
   "分享给苹果设备"
  },(dialog,index)->{
   try{
    if(index==0)resolveNodes(a,r,uris->pickOrShowQr(a,label,uris));
    else if(index==1)resolveNodes(a,r,uris->copy(a,String.join("\n",uris),uris.size()==1?"小火箭节点链接（ss://）已复制":"已复制 "+uris.size()+" 个小火箭节点链接（ss://）"));
    else if(index==2){String link=SubscriptionLinks.shadowrocketSub(rocketSubUrl(r),label);showQr(a,"小火箭订阅二维码",link,"打开 iPhone / iPad 小火箭，点左上角扫码即可添加订阅。");}
    else if(index==3){String link=SubscriptionLinks.shadowrocketSub(rocketSubUrl(r),label);copy(a,link,"小火箭订阅导入链接已复制，发送到苹果设备打开即可导入。");}
    else{resolveNodes(a,r,uris->shareText(a,String.join("\n",uris),label,"分享小火箭节点链接"));}
   }catch(Exception e){a.message("无法生成小火箭导入内容，请先核验订阅地址。");}
  }).setNegativeButton("取消",null).show();
 }
 static String rocketSubUrl(JSONObject r)throws Exception{
  String url=SubscriptionLinks.valid(r.getString("url"));
  return "fixed".equals(r.optString("phase"))?SubscriptionLinks.shadowrocketFixedUrl(url):url;
 }
 interface NodeCallback{void onReady(List<String> uris);}
 static void resolveNodes(MainActivity a,JSONObject r,NodeCallback cb){
  String ip=r.optString("ip"),pw=r.optString("password");
  if(!ip.isEmpty()&&!pw.isEmpty()&&ip.matches("[0-9]+\\.[0-9]+\\.[0-9]+\\.[0-9]+")&&!ip.equals("0.0.0.0")){
   String name=r.optString("label","Vultr-Proxy");if(name.isEmpty())name="Vultr-Proxy";
   cb.onReady(Collections.singletonList(SubscriptionLinks.ssUri(ip,8388,"chacha20-ietf-poly1305",pw,name)));
   return;
  }
  a.task("正在读取节点配置…",()->{
   String url=SubscriptionLinks.valid(r.getString("url"));
   Map<String,Object> cfg=Configs.parse(Book.download(url));
   List<String> uris=SubscriptionLinks.ssUris(Configs.nodes(cfg));
   a.ui(()->cb.onReady(uris));
  },false);
 }
 static void pickOrShowQr(MainActivity a,String title,List<String> uris){
  if(uris.size()==1){showQr(a,"小火箭节点二维码",uris.get(0),"打开 iPhone / iPad 小火箭，点左上角扫码即可导入节点。");return;}
  String[] names=new String[uris.size()];
  for(int i=0;i<uris.size();i++){String u=uris.get(i);int h=u.indexOf('#');names[i]=h>=0?Uri.decode(u.substring(h+1)):("节点 "+(i+1));}
  new AlertDialog.Builder(a).setTitle("选择要扫码的节点（"+title+"）").setItems(names,(d,i)->showQr(a,names[i],uris.get(i),"打开 iPhone / iPad 小火箭，点左上角扫码即可导入节点。")).setNegativeButton("取消",null).show();
 }
 static void showQr(MainActivity a,String title,String content,String hint){
  try{
   boolean[][] matrix=QrCode.encode(content);
   int size=matrix.length,quiet=4,total=size+quiet*2;
   int px=Math.max(4,a.dp(240)/total);
   Bitmap bmp=Bitmap.createBitmap(total*px,total*px,Bitmap.Config.ARGB_8888);
   int[] row=new int[total*px];
   Arrays.fill(row,Color.WHITE);
   for(int y=0;y<total*px;y++)bmp.setPixels(row,0,total*px,0,y,total*px,1);
   for(int y=0;y<size;y++){
    for(int x=0;x<size;x++){
     if(!matrix[y][x])continue;
     int sx=(x+quiet)*px,sy=(y+quiet)*px;
     for(int dy=0;dy<px;dy++)for(int dx=0;dx<px;dx++)bmp.setPixel(sx+dx,sy+dy,Color.BLACK);
    }
   }
   LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);box.setGravity(Gravity.CENTER_HORIZONTAL);box.setPadding(a.dp(20),a.dp(16),a.dp(20),a.dp(8));
   ImageView img=new ImageView(a);img.setImageBitmap(bmp);img.setBackgroundColor(Color.WHITE);img.setPadding(a.dp(8),a.dp(8),a.dp(8),a.dp(8));img.setAdjustViewBounds(true);img.setScaleType(ImageView.ScaleType.FIT_CENTER);
   box.addView(img,new LinearLayout.LayoutParams(a.dp(248),a.dp(248)));
   TextView note=a.label(hint+"\n含私密凭据，请勿公开截屏或外传。",13,a.MUTED);note.setGravity(Gravity.CENTER);note.setPadding(0,a.dp(12),0,0);box.addView(note);
   new AlertDialog.Builder(a).setTitle(title).setView(box).setPositiveButton("复制链接",(d,w)->copy(a,content,"小火箭导入链接已复制")).setNeutralButton("分享",(d,w)->shareText(a,content,title,"分享小火箭链接")).setNegativeButton("关闭",null).show();
  }catch(Exception e){a.message("无法生成二维码（"+e.getMessage()+"），请改用复制链接。");}
 }
 static void shareText(MainActivity a,String text,String subject,String chooser){Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text).putExtra(Intent.EXTRA_SUBJECT,subject);a.startActivity(Intent.createChooser(share,chooser));}
 static void copy(MainActivity a,String text,String feedback){android.content.ClipData clip=android.content.ClipData.newPlainText("私密订阅链接",text);android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);((android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(clip);android.widget.Toast.makeText(a,feedback,android.widget.Toast.LENGTH_LONG).show();}
}

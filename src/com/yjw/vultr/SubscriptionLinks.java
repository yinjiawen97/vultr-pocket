package com.yjw.vultr;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class SubscriptionLinks {
 public static String valid(String url){try{URI u=new URI(url);if(!("http".equals(u.getScheme())||"https".equals(u.getScheme()))||u.getHost()==null||u.getUserInfo()!=null||url.contains("\n")||url.contains("\r"))throw new IllegalArgumentException();return url;}catch(Exception e){throw new IllegalArgumentException("订阅地址无效，请先检查订阅。");}}
 public static String[] clientPackages(){return new String[]{"com.follow.clash","com.fclash.app"};}
 public static String clientName(String pkg){if("com.follow.clash".equals(pkg))return "FlClash · GitHub 官方版";if("com.fclash.app".equals(pkg))return "FlClash · SumCheung 版";throw new IllegalArgumentException("不支持的导入客户端");}
 public static String[] clients(boolean official,boolean alternative){return official?(alternative?clientPackages():new String[]{"com.follow.clash"}):(alternative?new String[]{"com.fclash.app"}:new String[0]);}
 static String encode(String s){try{return URLEncoder.encode(s,"UTF-8").replace("+","%20");}catch(Exception e){throw new IllegalArgumentException("无法生成导入链接");}}
 public static String flclash(String url){return "flclash://install-config?url="+encode(valid(url));}
 // Verge's parser treats everything after url= as the URL; put name first.
 public static String verge(String url,String name){return "clash-verge://install-config?name="+encode(name)+"&url="+encode(valid(url));}
 public static String shadowrocketSub(String url,String name){String valid=valid(url);String encoded=Base64.getUrlEncoder().withoutPadding().encodeToString(valid.getBytes(StandardCharsets.UTF_8));String remark=name==null?"":name.trim();return "shadowrocket://add/sub://"+encoded+(remark.isEmpty()?"":"?remark="+encode(remark));}
 public static String shadowrocketFixedUrl(String url){String valid=valid(url);int hash=valid.indexOf('#');String base=hash>=0?valid.substring(0,hash):valid;String frag=hash>=0?valid.substring(hash):"";if(base.contains("format=ss"))return valid;return base+(base.contains("?")?"&":"?")+"format=ss"+frag;}
 public static String ssUri(String server,int port,String cipher,String password,String name){
  if(server==null||server.trim().isEmpty()||server.contains("\n")||server.contains("\r")||server.contains(" "))throw new IllegalArgumentException("节点服务器地址无效");
  if(port<1||port>65535)throw new IllegalArgumentException("节点端口无效");
  if(password==null||password.isEmpty()||password.contains("\n")||password.contains("\r"))throw new IllegalArgumentException("节点密码无效");
  String method=(cipher==null||cipher.trim().isEmpty())?"chacha20-ietf-poly1305":cipher.trim();
  String userInfo=Base64.getUrlEncoder().withoutPadding().encodeToString((method+":"+password).getBytes(StandardCharsets.UTF_8));
  String host=server.trim();if(host.contains(":")&&!host.startsWith("["))host="["+host+"]";
  String remark=name==null?"":name.trim();
  return "ss://"+userInfo+"@"+host+":"+port+(remark.isEmpty()?"":"#"+encode(remark));
 }
 public static List<String> ssUris(List<Map<String,Object>> nodes){
  List<String> out=new ArrayList<>();
  for(Map<String,Object> n:nodes){
   if(!"ss".equalsIgnoreCase(String.valueOf(n.get("type"))))continue;
   Object server=n.get("server"),port=n.get("port"),password=n.get("password");
   if(!(server instanceof String)||!(port instanceof Number)||!(password instanceof String)||((String)password).isEmpty())continue;
   String cipher=n.get("cipher") instanceof String?(String)n.get("cipher"):"chacha20-ietf-poly1305";
   String name=n.get("name") instanceof String?(String)n.get("name"):"Vultr-Proxy";
   out.add(ssUri((String)server,((Number)port).intValue(),cipher,(String)password,name));
  }
  if(out.isEmpty())throw new IllegalArgumentException("订阅中未找到可导出的 Shadowsocks 节点。");
  return out;
 }
}

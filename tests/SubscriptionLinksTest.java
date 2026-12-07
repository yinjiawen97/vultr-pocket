import com.yjw.vultr.SubscriptionLinks;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
public class SubscriptionLinksTest {
 public static void main(String[] args)throws Exception{
  String url="https://example.test/sub/token?a=1&b=hello%20world#fragment";
  String fl=SubscriptionLinks.flclash(url);if(!URLDecoder.decode(new URI(fl).getRawQuery().substring(4),"UTF-8").equals(url))throw new AssertionError("nested URL changed");
  String verge=SubscriptionLinks.verge(url,"硅谷 & 节点");String query=new URI(verge).getRawQuery();if(!query.startsWith("name="))throw new AssertionError("name must precede url");if(!URLDecoder.decode(query.substring(query.indexOf("&url=")+5),"UTF-8").equals(url))throw new AssertionError("Verge URL changed");
  String srSub=SubscriptionLinks.shadowrocketSub("https://example.test/sub/tok","硅谷 节点");
  if(!srSub.startsWith("shadowrocket://add/sub://"))throw new AssertionError("shadowrocket prefix");
  String b64Part=srSub.substring("shadowrocket://add/sub://".length(),srSub.indexOf("?remark="));
  String decodedSub=new String(Base64.getUrlDecoder().decode(b64Part),StandardCharsets.UTF_8);
  if(!decodedSub.equals("https://example.test/sub/tok"))throw new AssertionError("shadowrocket sub decoded mismatch");
  if(!URLDecoder.decode(srSub.substring(srSub.indexOf("?remark=")+8),"UTF-8").equals("硅谷 节点"))throw new AssertionError("shadowrocket remark mismatch");
  if(!SubscriptionLinks.shadowrocketFixedUrl("https://example.test/sub/tok").equals("https://example.test/sub/tok?format=ss"))throw new AssertionError("fixed ss format");
  if(!SubscriptionLinks.shadowrocketFixedUrl("https://example.test/sub/tok?format=ss").equals("https://example.test/sub/tok?format=ss"))throw new AssertionError("fixed ss idempotent");
  String ss=SubscriptionLinks.ssUri("64.177.116.227",8388,"chacha20-ietf-poly1305","secretpw","Vultr 节点");
  if(!ss.startsWith("ss://")||!ss.contains("@64.177.116.227:8388#"))throw new AssertionError("ss uri structure");
  String userInfo=new String(Base64.getUrlDecoder().decode(ss.substring(5,ss.indexOf('@'))),StandardCharsets.UTF_8);
  if(!userInfo.equals("chacha20-ietf-poly1305:secretpw"))throw new AssertionError("ss userinfo mismatch");
  Map<String,Object> node=new LinkedHashMap<>();node.put("name","日本");node.put("type","ss");node.put("server","203.0.113.1");node.put("port",8388);node.put("cipher","chacha20-ietf-poly1305");node.put("password","pw123");
  List<String> list=SubscriptionLinks.ssUris(Collections.singletonList(node));
  if(list.size()!=1||!list.get(0).contains("@203.0.113.1:8388#"))throw new AssertionError("ssUris extraction");
  for(String value:new String[]{"file:///secret","intent://whatever","javascript:alert(1)","https://user:pass@example.test/","http://","https://example.test/\n"}){boolean invalid=false;try{SubscriptionLinks.valid(value);}catch(IllegalArgumentException e){invalid=true;}if(!invalid)throw new AssertionError("invalid URL accepted");}
  if(SubscriptionLinks.clients(false,false).length!=0||SubscriptionLinks.clients(true,false).length!=1||SubscriptionLinks.clients(false,true).length!=1||SubscriptionLinks.clients(true,true).length!=2)throw new AssertionError("client availability cases");
  if(!SubscriptionLinks.clients(false,true)[0].equals("com.fclash.app")||!SubscriptionLinks.clients(true,true)[0].equals("com.follow.clash"))throw new AssertionError("explicit package routing");
  if(!SubscriptionLinks.clientName("com.follow.clash").contains("官方")||!SubscriptionLinks.clientName("com.fclash.app").contains("SumCheung"))throw new AssertionError("indistinguishable clients");
  try{SubscriptionLinks.clientName("com.unknown.clash");throw new AssertionError("unknown target accepted");}catch(IllegalArgumentException expected){}
  System.out.println("PASS: subscription encoding, Shadowrocket links, Verge parameters, URL validation, both/one/no clients and explicit package allowlist");
 }
}

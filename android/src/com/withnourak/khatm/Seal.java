package com.withnourak.khatm;
import java.math.BigInteger;
import java.security.*;
import java.security.spec.RSAPublicKeySpec;
/** A page update is opened only if the app's owner signed it. The private key is never in the repository, so a changed file there is refused. */
final class Seal {
  static final String KEY="C5688B45BADFCC3F25C3EB0420E2E33ECA5E0971F60DE5FE74358839DC6718F5993526DDA70BD3297168506864FC7BEA7C7E4E7FF7797C2ABC9FD72649EDC250CCBBD53CBCDCCB7BFE88211B800783C8637CBADE5290AB0D84ACF1A13FE5A87DDED79B70457A1D43A2E5DC239A4D581103214F1AC957FAAF8E5DDD2E9806CE22F801A4D41A65CEB58AB3A7BC75E64120DDF70B23FF4F37B66EED116FA709368C61BDBFCE75C62732067F35DC3BAD2D146B61BC5903068212845755C3867ED28FC7A73417BAE7856D7B1025234154AED90EF90713E02897E133084920BC110C14AF5CC6C7E1A74591BBC1C37C35BE6558FAB56BC8C97AF54DE2B46B53822A6465";
  static String text(int web,String sha,int api,int apk){ return "khatm|"+web+"|"+sha.toLowerCase(java.util.Locale.US)+"|"+api+"|"+apk; }
  static boolean ok(int web,String sha,int api,int apk,String sig){
    try { if(sig==null||!sig.matches("[0-9a-f]{512}")) return false;
      byte[] b=new byte[256]; for(int i=0;i<256;i++) b[i]=(byte)Integer.parseInt(sig.substring(2*i,2*i+2),16);
      Signature s=Signature.getInstance("SHA256withRSA"); s.initVerify(KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(new BigInteger(KEY,16),BigInteger.valueOf(65537))));
      s.update(text(web,sha,api,apk).getBytes("UTF-8")); return s.verify(b);
    } catch(Exception e){ return false; } }
}

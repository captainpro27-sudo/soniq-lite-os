package org.soniqlite;
import java.io.IOException;
import java.net.*;
import java.util.Arrays;
import javax.net.ssl.*;

/** Per-connection TLS policy. Bundled CA trust; HTTPS hostname checks retained. */
final class Tls12Factory extends SSLSocketFactory {
 private final SSLSocketFactory delegate;
 private final int rootCount;
 private String details="No TLS socket created yet";
 Tls12Factory(android.content.Context app) throws Exception {
  java.security.Provider provider=org.conscrypt.Conscrypt.newProvider();
  SSLContext context=SSLContext.getInstance("TLSv1.2",provider);
  java.security.KeyStore roots=java.security.KeyStore.getInstance(java.security.KeyStore.getDefaultType());
  roots.load(null,null);
  java.security.cert.CertificateFactory parser=java.security.cert.CertificateFactory.getInstance("X.509");
  int count=0;
  try(java.io.DataInputStream in=new java.io.DataInputStream(app.getAssets().open("ota-ca.derpack"))){
   int expected=in.readInt();
   if(expected!=119)throw new java.security.GeneralSecurityException("Unexpected OTA root count: "+expected);
   for(int i=0;i<expected;i++){
    int length=in.readInt();
    if(length<1||length>65536)throw new java.security.GeneralSecurityException("Invalid OTA certificate length");
    byte[] der=new byte[length]; in.readFully(der);
    java.security.cert.Certificate cert=parser.generateCertificate(new java.io.ByteArrayInputStream(der));
    roots.setCertificateEntry("root-"+count,cert); count++;
   }
   if(in.read()!=-1)throw new java.security.GeneralSecurityException("Unexpected OTA trust data");
  }
  if(count!=119||roots.size()!=count)throw new java.security.GeneralSecurityException("Incomplete OTA trust store: "+count);
  TrustManagerFactory trust=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
  trust.init(roots);
  context.init(null,trust.getTrustManagers(),null);
  rootCount=count;
  delegate=context.getSocketFactory();
  details="Provider: "+provider.getName()+" "+provider.getVersion()+"\nBundled CA roots: "+rootCount;
 }
 String details(){return details;}
 private Socket configure(Socket socket) throws IOException {
  if(!(socket instanceof SSLSocket)){socket.close();throw new IOException("Expected SSL socket");}
  SSLSocket ssl=(SSLSocket)socket;
  details="Provider: Conscrypt 2.5.2\nBundled CA roots: "+rootCount;
  if(!Arrays.asList(ssl.getSupportedProtocols()).contains("TLSv1.2")){ssl.close();throw new IOException("TLS 1.2 unavailable");}
  ssl.setEnabledProtocols(new String[]{"TLSv1.2"});
  details+="\nEnabled for request: "+Arrays.toString(ssl.getEnabledProtocols())+"\nEnabled cipher count: "+ssl.getEnabledCipherSuites().length;
  return ssl;
 }
 public String[] getDefaultCipherSuites(){return delegate.getDefaultCipherSuites();}
 public String[] getSupportedCipherSuites(){return delegate.getSupportedCipherSuites();}
 public Socket createSocket() throws IOException{return configure(delegate.createSocket());}
 public Socket createSocket(Socket s,String h,int p,boolean close)throws IOException{return configure(delegate.createSocket(s,h,p,close));}
 public Socket createSocket(String h,int p)throws IOException{return configure(delegate.createSocket(h,p));}
 public Socket createSocket(String h,int p,InetAddress l,int lp)throws IOException{return configure(delegate.createSocket(h,p,l,lp));}
 public Socket createSocket(InetAddress h,int p)throws IOException{return configure(delegate.createSocket(h,p));}
 public Socket createSocket(InetAddress h,int p,InetAddress l,int lp)throws IOException{return configure(delegate.createSocket(h,p,l,lp));}
}

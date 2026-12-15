package uk.co.plainage.preview;

import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.content.*;
import android.net.Uri;
import android.security.keystore.*;
import android.hardware.biometrics.BiometricPrompt;
import android.hardware.biometrics.BiometricManager.Authenticators;
import java.io.*;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;

public class Wallet extends Activity {
    // Public test fixture. Never trust this issuer for real decisions.
    static final String DEMO="";
    static final int ink=0xff103e40, mint=0xff96efc4, paper=0xfff3f7f5;
    LinearLayout body;
    KeyStore ks;
    File file;
    String host,nonce;
    int age=18;
    CancellationSignal pending;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        file=new File(getNoBackupFilesDir(),"wallet");
        try{ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null); open(getIntent());}
        catch(Exception e){problem();}
    }
    protected void onNewIntent(Intent i){super.onNewIntent(i); cancel();setIntent(i);open(i);}
    void cancel(){if(pending!=null){CancellationSignal c=pending;pending=null;c.cancel();}}
    protected void onDestroy(){cancel();super.onDestroy();}
    void open(Intent i){
        host=null;
        if(i.getData()!=null){
            java.util.regex.Matcher m=java.util.regex.Pattern.compile("plainage://check/((?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63})/(16|18|21)/([A-Za-z0-9_-]{43})").matcher(i.getDataString());
            if(!m.matches()||m.group(1).length()>253){page("Invalid request");button("Close",v->finish());return;}
            host=m.group(1);age=Integer.parseInt(m.group(2));nonce=m.group(3);
        }
        home();
    }
    void page(String title){
        ScrollView s=new ScrollView(this);s.setBackgroundColor(paper);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(23),dp(34),dp(23),dp(46));s.addView(body);
        s.setOnApplyWindowInsetsListener((v,w)->{Insets a=w.getInsets(WindowInsets.Type.systemBars());v.setPadding(a.left,a.top,a.right,a.bottom);return w;});
        setContentView(s);
        TextView logo=line("   PlainAge    /    PREVIEW",16,true);
        logo.setCompoundDrawablesWithIntrinsicBounds(getDrawable(getResources().getIdentifier("icon","drawable",getPackageName())),null,null,null);
        logo.setGravity(Gravity.CENTER_VERTICAL);
        line(title,31,true);
    }
    TextView line(String t,int size,boolean bold){
        TextView v=new TextView(this);v.setText(t);v.setTextColor(ink);v.setTextSize(size);
        if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(0,dp(9),0,dp(10));body.addView(v);return v;
    }
    void box(String str){
        TextView t=line(str,20,true);GradientDrawable g=new GradientDrawable();g.setColor(ink);g.setCornerRadius(dp(18));t.setBackground(g);
        t.setPadding(dp(20),dp(22),dp(20),dp(22));t.setTextColor(mint);
    }
    void button(String t,View.OnClickListener l){
        Button b=new Button(this);b.setText(t);b.setTextSize(16);b.setAllCaps(false);b.setTextColor(ink);
        GradientDrawable g=new GradientDrawable();g.setColor(mint);g.setCornerRadius(dp(16));b.setBackground(g);
        b.setFilterTouchesWhenObscured(true);b.setOnClickListener(l);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(12);body.addView(b,p);
    }
    void home(){
        try{
            String[] tickets=read();
            page(host==null?"Your age pass":"Share a result?");
            if(host!=null){
                line("Send to",15,false);line(host,20,true);
                box("Are you "+age+" or older?");
                line("Only approve if you started this check on that exact site. The link itself does not prove who asked.",16,false);
            }else box(tickets.length==0?"No pass yet":tickets[0].split("\\.")[1]+"+    /    "+tickets.length+" uses left");
            line(PIN.isEmpty()?"Test mode  •  No identity check":"Independent issuer  •  Pilot",16,true);
            if(tickets.length==0&&!PIN.isEmpty()){
                line("Your issuer needs four public keys. The private keys stay on this phone. Import the signed file after enrolment. Delete any external copies afterwards.",16,false);
                if(!ks.containsAlias("k1"))button("Prepare enrolment",v->make(0));
                else{
                    button("Export public keys",v->exportKeys());
                    button("Import signed passes",v->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"),2));
                    button("Reset enrolment",v->erase());
                }
            }else if(tickets.length==0){
                line("Choose a fictional threshold to try. No birth date or ID is needed.",17,false);
                if(host==null)for(int a:new int[]{16,18,21})button("Create a "+a+"+ test pass",v->make(a));
                else button("Create a "+age+"+ test pass",v->make(age));
            }else if(!tickets[0].split("\\.")[1].equals(""+age) && host!=null){
                line("No matching pass. Nothing has been shared.",17,false);
            }else{
                line("Shares a yes with a one-use signed proof. No name, date of birth or permanent device ID. Declining sends nothing.",17,false);
                button(host==null?"Try a private check":"Unlock and share yes",v->sign(tickets));
            }
            if(host!=null)button("Decline and close",v->finish());
            else if(tickets.length>0)button("Delete pass",v->erase());
            if(host==null)button("Try a document scan",v->startActivity(new Intent(this,Scan.class)));
            line("Encrypted on this device  •  No account",14,false);
        }catch(Exception e){problem();}
    }
    void problem(){page("Pass unavailable");line("Check your screen lock and try again. You can reset the encrypted wallet here.",17,false);button("Reset wallet",v->erase());button("Close",v->finish());}
    void erase(){
        new AlertDialog.Builder(this).setMessage("Delete all local passes and keys?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{
            try{clear();home();}catch(Exception e){finish();}
        }).show();
    }
    void clear() throws Exception{
        for(String k:Collections.list(ks.aliases()))ks.deleteEntry(k);
        if(file.exists()&&!file.delete())throw new IOException();
    }
    static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    static String enc(byte[] b){return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    String[] read() throws Exception{
        if(!file.exists())return new String[0];
        byte[] b=java.nio.file.Files.readAllBytes(file.toPath());
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,ks.getKey("aes",null),new GCMParameterSpec(128,b,0,12));
        String s=new String(c.doFinal(b,12,b.length-12),StandardCharsets.UTF_8);
        return s.isEmpty()?new String[0]:s.split("\n");
    }
    void save(String[] t)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,ks.getKey("aes",null));
        File tmp=new File(getNoBackupFilesDir(),"new");
        try(FileOutputStream f=new FileOutputStream(tmp)){f.write(c.getIV());f.write(c.doFinal(bytes(String.join("\n",t))));f.getFD().sync();}
        if(!tmp.renameTo(file))throw new IOException();
    }
    static final String PIN="";
    void exportKeys(){
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"age-request.txt");
        startActivityForResult(i,1);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        try{
            if(request==1){
                try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){
                    for(int j=4;j>0;j--)out.write(bytes(enc(ks.getCertificate("k"+j).getPublicKey().getEncoded())+"\n"));
                }
                line("Public keys exported. Give the request only to your issuer.",15,true);
            }else if(request==2){
                String[] tickets=new String[4];
                PublicKey issuer=KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(PIN)));
                try(InputStream in=getContentResolver().openInputStream(data.getData())){
                    ByteArrayOutputStream buf=new ByteArrayOutputStream();
                    int b;while((b=in.read())!=-1){if(buf.size()>=2048)throw new IOException();buf.write(b);}
                    tickets=buf.toString("UTF-8").trim().split("\n");
                    if(tickets.length!=4)throw new IOException();
                }
                for(int j=0;j<4;j++){
                    String[] x=tickets[j].split("\\.",-1);
                    if(x.length!=5||!x[0].equals("PA0")||!x[1].matches("16|18|21")||!x[1].equals(tickets[0].split("\\.")[1])||!x[2].matches("[0-9]{5}")||Long.parseLong(x[2])<=System.currentTimeMillis()/86400000||!x[3].equals(enc(ks.getCertificate("k"+(4-j)).getPublicKey().getEncoded())))throw new IOException();
                    Signature sig=Signature.getInstance("SHA256withECDSA");sig.initVerify(issuer);
                    sig.update(bytes(tickets[j].substring(0,tickets[j].lastIndexOf('.'))));
                    if(!sig.verify(Base64.getUrlDecoder().decode(x[4])))throw new IOException();
                }
                save(tickets);home();
            }
        }catch(Exception e){line("File rejected. Check the issuer, expiry and matching request.",16,true);}
    }
    void make(int a){
        if(!getSystemService(KeyguardManager.class).isDeviceSecure()){line("Set up an Android screen lock first.",16,true);return;}
        page("Preparing keys…");
        try{
            clear();
            KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder("aes",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setKeySize(256).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());g.generateKey();
            PrivateKey demo=!PIN.isEmpty()?null:KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(DEMO)));
            String[] t=new String[4];
            for(int j=0;j<t.length;j++){
                KeyPairGenerator p=KeyPairGenerator.getInstance("EC","AndroidKeyStore");
                p.initialize(new KeyGenParameterSpec.Builder("k"+(4-j),KeyProperties.PURPOSE_SIGN).setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1")).setDigests("SHA-256").setUserAuthenticationRequired(true).setUserAuthenticationParameters(0,KeyProperties.AUTH_BIOMETRIC_STRONG|KeyProperties.AUTH_DEVICE_CREDENTIAL).build());
                String pub=enc(p.generateKeyPair().getPublic().getEncoded());
                if(!PIN.isEmpty()) continue;
                String msg="PA0."+a+"."+(System.currentTimeMillis()/86400000+7)+"."+pub;
                Signature sig=Signature.getInstance("SHA256withECDSA");sig.initSign(demo);sig.update(bytes(msg));t[j]=msg+"."+enc(sig.sign());
            }
            if(PIN.isEmpty())save(t);
            home();
        }catch(Exception e){problem();}
    }
    void sign(String[] t){
        if(pending!=null)return;
        try{
            if(Long.parseLong(t[0].split("\\.")[2])<=System.currentTimeMillis()/86400000){line("Expired. Delete and recreate the pass.",16,true);return;}
            Signature sig=Signature.getInstance("SHA256withECDSA");sig.initSign((PrivateKey)ks.getKey("k"+t.length,null));
            CancellationSignal token=new CancellationSignal();pending=token;
            new BiometricPrompt.Builder(this).setTitle(host==null?"Local test only":"Share "+age+"+ with "+host).setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG|Authenticators.DEVICE_CREDENTIAL).build().authenticate(new BiometricPrompt.CryptoObject(sig),token,getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                public void onAuthenticationError(int code,CharSequence msg){if(token==pending){pending=null;line(msg.toString(),16,false);}}
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r){
                    if(token!=pending)return;pending=null;
                    try{
                        Signature s=r.getCryptoObject().getSignature();
                        String origin=host==null?"local":"https://"+host;
                        s.update(bytes(t[0]+"|"+origin+"|"+(host==null?"test":nonce)));
                        String proof=t[0]+"."+enc(s.sign());
                        if(host==null){
                            Signature check=Signature.getInstance("SHA256withECDSA");check.initVerify(ks.getCertificate("k"+t.length));check.update(bytes(t[0]+"|local|test"));
                            if(!check.verify(Base64.getUrlDecoder().decode(proof.split("\\.")[5])))throw new GeneralSecurityException();
                            page("Test passed");box(t[0].split("\\.")[1]+"+    /    Yes");line("Your phone signed the test. Nothing was sent and no use was spent.",17,false);button("Done",v->home());return;
                        }
                        save(Arrays.copyOfRange(t,1,t.length));ks.deleteEntry("k"+t.length);
                        startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(origin+"/plainage/return#"+proof)).addCategory(Intent.CATEGORY_BROWSABLE));finish();
                    }catch(Exception e){problem();}
                }
            });
        }catch(Exception e){pending=null;problem();}
    }
}

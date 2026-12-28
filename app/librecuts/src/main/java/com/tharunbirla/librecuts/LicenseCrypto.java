package com.tharunbirla.librecuts;

import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.Provider;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/** Verifies the exact signed bytes; no JSON canonicalization on Android. */
public final class LicenseCrypto {
    private LicenseCrypto(){}
    public static byte[] verify(String rawPublic,String payload,String signed) throws Exception {
        if (rawPublic==null||!rawPublic.matches("[a-f0-9]{64}")) throw new Exception("Не настроен открытый ключ CLIENT");
        byte[] key=new byte[44];
        byte[] prefix={0x30,0x2a,0x30,0x05,0x06,0x03,0x2b,0x65,0x70,0x03,0x21,0x00};
        System.arraycopy(prefix,0,key,0,prefix.length);
        for(int i=0;i<32;i++)key[12+i]=(byte)Integer.parseInt(rawPublic.substring(i*2,i*2+2),16);
        byte[] raw=Base64.getDecoder().decode(payload), sig=Base64.getDecoder().decode(signed);
        if(raw.length==0||raw.length>16384||sig.length!=64)throw new Exception("Неверный формат лицензии");
        KeyFactory factory;Signature verifier;
        try{factory=KeyFactory.getInstance("Ed25519");verifier=Signature.getInstance("Ed25519");}
        catch(java.security.GeneralSecurityException unavailable){
            // Explicit provider instance, no modification of the platform provider list.
            Provider provider=(Provider)Class.forName("org.bouncycastle.jce.provider.BouncyCastleProvider").getDeclaredConstructor().newInstance();
            factory=KeyFactory.getInstance("Ed25519",provider);verifier=Signature.getInstance("Ed25519",provider);
        }
        PublicKey publicKey=factory.generatePublic(new X509EncodedKeySpec(key));verifier.initVerify(publicKey);verifier.update(raw);
        if(!verifier.verify(sig))throw new Exception("Недействительная подпись лицензии");
        return raw;
    }
}

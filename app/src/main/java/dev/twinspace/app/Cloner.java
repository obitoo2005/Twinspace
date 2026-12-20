package dev.twinspace.app;

import android.content.*;
import android.content.pm.*;
import android.security.keystore.*;
import com.android.apksig.ApkSigner;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.zip.*;

final class Cloner {
    interface Progress { void show(String message); }
    static String id(String source,int slot) {
        if(slot<1 || slot>999) throw new IllegalArgumentException("Use a copy number from 1 to 999.");
        return source+".twin"+slot;
    }

    private static ApkSigner.SignerConfig signer(String name) throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if(!store.containsAlias(name)) {
            KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA","AndroidKeyStore");
            gen.initialize(new KeyGenParameterSpec.Builder(name,KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)
                    .setKeySize(2048).setDigests(KeyProperties.DIGEST_SHA256)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1).build());
            gen.generateKeyPair();
        }
        return new ApkSigner.SignerConfig.Builder("Twinspace",(PrivateKey)store.getKey(name,null),
                List.of((X509Certificate)store.getCertificate(name))).build();
    }

    static void create(Context context,String source,int slot,String label,File dir,Progress progress) throws Exception {
        PackageManager pm=context.getPackageManager();
        PackageInfo info=pm.getPackageInfo(source,PackageManager.GET_PERMISSIONS);
        String name=id(source,slot);
        if(name.length()>223) throw new IOException("Package name too long");
        Set<String> permissions=new HashSet<>();
        if(info.permissions!=null) for(PermissionInfo p:info.permissions) permissions.add(p.name);
        List<String> paths=new ArrayList<>();
        paths.add(info.applicationInfo.sourceDir);
        if(info.applicationInfo.splitSourceDirs!=null) Collections.addAll(paths,info.applicationInfo.splitSourceDirs);
        if(!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create temporary folder");
        ApkSigner.SignerConfig key=signer(name);
        for(int j=0;j<paths.size();j++) {
            progress.show("Preparing APK "+(j+1)+" of "+paths.size());
            File temp=new File(dir,"unsigned.tmp");
            File output=new File(dir,j==0?"base.apk":"split"+j+".apk");
            try {
                rewrite(paths.get(j),temp,source,name,label,permissions);
                progress.show("Signing APK "+(j+1)+" of "+paths.size());
                new ApkSigner.Builder(List.of(key)).setInputApk(temp).setOutputApk(output)
                        .setMinSdkVersion(31).setV1SigningEnabled(false).setV2SigningEnabled(true)
                        .setV3SigningEnabled(false).setV4SigningEnabled(false).build().sign();
            } finally { temp.delete(); }
        }
        if(pm.getPackageInfo(source,0).lastUpdateTime!=info.lastUpdateTime)
            throw new IOException("Source changed while copying. Try again.");
    }

    private static void rewrite(String path,File dest,String source,String name,String label,Set<String> perms) throws Exception {
        try(ZipFile zip=new ZipFile(path);
            FileOutputStream file=new FileOutputStream(dest);
            ZipOutputStream out=new ZipOutputStream(file)) {
            Enumeration<? extends ZipEntry> entries=zip.entries();
            byte[] buffer=new byte[131072];
            while(entries.hasMoreElements()) {
                ZipEntry old=entries.nextElement();
                String entry=old.getName();
                if(old.isDirectory() || entry.toUpperCase(Locale.ROOT).matches("META-INF/([^/]+\\.(RSA|DSA|EC|SF)|MANIFEST\\.MF|SIG-[^/]+)")) continue;
                ZipEntry next=new ZipEntry(entry);
                next.setTime(1609459200000L);
                try(InputStream in=zip.getInputStream(old)) {
                    if(entry.equals("AndroidManifest.xml")) {
                        if(old.getSize()>16777216) throw new IOException("Manifest too large");
                        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                        int n;
                        while((n=in.read(buffer))!=-1) bytes.write(buffer,0,n);
                        byte[] xml=new ManifestEditor(bytes.toByteArray()).edit(source,name,label,perms);
                        out.putNextEntry(next);
                        out.write(xml);
                    } else {
                        if(old.getMethod()==ZipEntry.STORED) {
                            next.setMethod(ZipEntry.STORED);
                            next.setSize(old.getSize());
                            next.setCompressedSize(old.getSize());
                            next.setCrc(old.getCrc());
                            int align=entry.endsWith(".so")?16384:4;
                            long pos=file.getChannel().position()+30+entry.getBytes(StandardCharsets.UTF_8).length;
                            int pad=(int)((-pos)&(align-1));
                            if(pad!=0) {
                                if(pad<4) pad+=align;
                                byte[] extra=new byte[pad];
                                extra[0]=0x54; extra[1]=0x57;
                                extra[2]=(byte)(pad-4); extra[3]=(byte)((pad-4)>>8);
                                next.setExtra(extra);
                            }
                        }
                        out.putNextEntry(next);
                        int n;
                        while((n=in.read(buffer))!=-1) out.write(buffer,0,n);
                    }
                    out.closeEntry();
                }
            }
        }
    }
}

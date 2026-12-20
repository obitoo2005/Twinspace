package dev.twinspace.app;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Edit only selected AXML attribute values. Existing indices and resource IDs stay stable. */
final class ManifestEditor {
    private final ByteBuffer b;
    private final ArrayList<String> strings = new ArrayList<>();
    private final Map<String,Integer> added = new HashMap<>();
    private final ByteArrayOutputStream data = new ByteArrayOutputStream();
    private final boolean utf8;
    private final int pool, end, count, start;
    private int u16(int p) { return Short.toUnsignedInt(b.getShort(p)); }
    private int i(int p) { return b.getInt(p); }
    private String at(int p) { return i(p) < 0 ? "" : strings.get(i(p)); }

    ManifestEditor(byte[] bytes) throws IOException {
        b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        pool = u16(2);
        if (u16(0)!=3 || u16(pool)!=1 || u16(pool+2)!=28 || i(pool+12)!=0)
            throw new IOException("Unsupported manifest format");
        end = pool + i(pool+4);
        count = i(pool+8);
        start = pool + i(pool+20);
        utf8 = (i(pool+16)&256)!=0;
        for (int k=0;k<count;k++) {
            int p=start+i(pool+28+k*4);
            int n;
            if (utf8) {
                p += b.get(p)<0 ? 2 : 1;
                n=b.get(p++)&255;
                if(n>=128) n=((n&127)<<8)|(b.get(p++)&255);
            } else {
                n=u16(p); p+=2;
                if(n>=32768) { n=((n&32767)<<16)|u16(p); p+=2; }
                n*=2;
            }
            strings.add(new String(bytes,p,n,utf8?StandardCharsets.UTF_8:StandardCharsets.UTF_16LE));
        }
    }
    private void length8(int n) {
        if(n>32767) throw new IllegalArgumentException("Manifest string too long");
        if(n>=128) data.write(128|(n>>8));
        data.write(n);
    }
    private int append(String s) {
        if(added.containsKey(s)) return added.get(s);
        int index=count+added.size();
        added.put(s,index);
        byte[] raw=s.getBytes(utf8?StandardCharsets.UTF_8:StandardCharsets.UTF_16LE);
        if(utf8) { length8(s.length()); length8(raw.length); }
        else {
            if(s.length()>32767) throw new IllegalArgumentException("Manifest string too long");
            data.write(s.length()); data.write(s.length()>>8);
        }
        data.write(raw,0,raw.length);
        data.write(0);
        if(!utf8) data.write(0);
        return index;
    }
    private final List<Integer> offsets=new ArrayList<>();
    private void replace(int a,String s) {
        if(!added.containsKey(s)) offsets.add(end-start+data.size());
        int index=append(s);
        b.putInt(a+8,index);
        b.put(a+15,(byte)3);
        b.putInt(a+16,index);
    }
    private static final Set<String> COMPONENTS=Set.of("application","activity","activity-alias","provider","service","receiver","instrumentation");
    private static final Set<String> CLASSES=Set.of("targetActivity","parentActivityName","backupAgent","appComponentFactory","manageSpaceActivity","zygotePreloadName");
    byte[] edit(String original,String target,String label,Set<String> permissions) throws IOException {
        boolean found=false;
        int depth=0;
        for(int p=end;p<b.limit();) {
            int size=i(p+4);
            if(size<8 || size>b.limit()-p) throw new IOException("Invalid XML chunk");
            if(u16(p)==0x103) depth--;
            if(u16(p)==0x102) {
                depth++;
                String tag=at(p+20);
                int a=p+16+u16(p+24);
                for(int j=0;j<u16(p+28);j++,a+=u16(p+26)) {
                    String key=at(a+4);
                    if(depth==1 && key.equals("sharedUserId")) throw new IOException("Shared user IDs are unsupported");
                    if(key.equals("label") && Set.of("application","activity","activity-alias").contains(tag)) {
                        replace(a,label);
                        continue;
                    }
                    if(b.get(a+15)!=3) continue;
                    String value=at(a+16);
                    if(depth==1 && key.equals("package") && value.equals(original)) {
                        replace(a,target); found=true;
                    } else if((key.equals("name") && COMPONENTS.contains(tag)) || CLASSES.contains(key)) {
                        if(value.startsWith(".")) replace(a,original+value);
                        else if(!value.contains(".") && !value.isEmpty()) replace(a,original+"."+value);
                    } else if(key.equals("authorities") && tag.equals("provider") && depth==3) {
                        String[] names=value.split(";");
                        for(int k=0;k<names.length;k++) names[k]=target+"."+names[k];
                        replace(a,String.join(";",names));
                    } else if(permissions.contains(value) && (key.endsWith("Permission") || key.equals("permission")
                            || (key.equals("name") && tag.contains("permission")))) {
                        replace(a,target+"."+value);
                    } else if((key.equals("taskAffinity") || key.equals("process")) && !value.isEmpty() && !value.startsWith(":")) {
                        replace(a,target+"."+value);
                    }
                }
            }
            p+=size;
        }
        if(!found) throw new IOException("The source package changed. Try again.");
        while(data.size()%4!=0) data.write(0);
        int shift=4*offsets.size(), extra=shift+data.size();
        ByteBuffer out=ByteBuffer.allocate(b.capacity()+extra).order(ByteOrder.LITTLE_ENDIAN);
        out.put(b.array(),0,start);
        for(int offset:offsets) out.putInt(offset);
        out.put(b.array(),start,end-start);
        out.put(data.toByteArray());
        out.put(b.array(),end,b.capacity()-end);
        out.putInt(4,out.capacity());
        out.putInt(pool+4,end-pool+extra);
        out.putInt(pool+8,count+offsets.size());
        out.putInt(pool+16,i(pool+16)&~1);
        out.putInt(pool+20,start-pool+shift);
        return out.array();
    }
}

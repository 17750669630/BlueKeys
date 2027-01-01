package io.bluekeys;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

final class VoiceWire implements Closeable {
    static final class Peer {
        final String id,ip;
        final int port;
        final byte[] key;
        Peer(String id,String ip,int port,byte[] key){
            if(!id.matches("[0-9a-f]{16}")||port<1024||port>65535||key.length!=32||!local(ip))
                throw new IllegalArgumentException("Invalid voice endpoint");
            this.id=id;this.ip=ip;this.port=port;this.key=key;
        }
        static boolean local(String ip){
            if(!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;
            try{return InetAddress.getByName(ip).isSiteLocalAddress();}catch(Exception e){return false;}
        }
        static Peer parse(String qr){
            String[] parts=qr.split("\\|",-1);
            if(parts.length!=5||!parts[0].equals("BKV1"))throw new IllegalArgumentException();
            return new Peer(parts[1],parts[2],Integer.parseInt(parts[3]),Base64.getDecoder().decode(parts[4]));
        }
        String encode(){return "BKV1|"+id+"|"+ip+"|"+port+"|"+Base64.getEncoder().encodeToString(key);}
    }
    private static final SecureRandom RANDOM=new SecureRandom();
    private final Socket socket=new Socket();
    private DataInputStream in;
    private DataOutputStream out;
    private final byte[] challenge=new byte[24];
    private SecretKeySpec key;
    void connect(Peer p)throws IOException{
        socket.connect(new InetSocketAddress(p.ip,p.port),2500);
        socket.setSoTimeout(5500);
        key=new SecretKeySpec(p.key,"AES");
        in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        in.readFully(challenge);
    }
    void send(int op,byte[] body)throws Exception{
        byte[] iv=new byte[12];RANDOM.nextBytes(iv);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(128,iv));
        c.updateAAD(challenge);c.updateAAD(new byte[]{(byte)op});
        byte[] data=c.doFinal(body);
        out.writeByte(op);out.writeInt(iv.length+data.length);out.write(iv);out.write(data);out.flush();
    }
    static final class RemoteError extends IOException {RemoteError(String msg){super(msg);}}
    String read(int expected)throws Exception{
        int op=in.readUnsignedByte(),n=in.readInt();
        if((op!=expected&&op!=127)||n<28||n>32768)throw new IOException();
        byte[] data=new byte[n];in.readFully(data);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,data,0,12));
        c.updateAAD(challenge);c.updateAAD(new byte[]{(byte)op});
        String result=new String(c.doFinal(data,12,n-12),StandardCharsets.UTF_8);
        if(op==127)throw new RemoteError(result);
        return result;
    }
    Peer bind(Peer pair)throws Exception{
        connect(pair);send(1,"pair".getBytes(StandardCharsets.UTF_8));
        return new Peer(pair.id,pair.ip,pair.port,Base64.getDecoder().decode(read(101)));
    }
    void ping(Peer p)throws Exception{
        connect(p);send(2,"ping".getBytes(StandardCharsets.UTF_8));
        if(!"ok".equals(read(102)))throw new IOException();
    }
    String transcribe(Peer p,byte[] pcm)throws Exception{
        connect(p);socket.setSoTimeout(90000);send(3,pcm);return read(103);
    }
    void beginStream(Peer p)throws Exception{
        connect(p);socket.setSoTimeout(25000);send(6,"stream".getBytes(StandardCharsets.UTF_8));
        if(!"ready".equals(read(106)))throw new IOException("stream unavailable");
    }
    String streamChunk(int sequence,byte[] pcm)throws Exception{
        if(sequence<0||pcm.length==0||pcm.length>32000||pcm.length%2!=0)throw new IOException("invalid PCM frame");
        ByteArrayOutputStream data=new ByteArrayOutputStream(pcm.length+4);
        DataOutputStream frame=new DataOutputStream(data);frame.writeInt(sequence);frame.write(pcm);frame.flush();
        send(7,data.toByteArray());return read(107);
    }
    String endStream()throws Exception{
        send(8,"end".getBytes(StandardCharsets.UTF_8));return read(103);
    }
    void prepareText(Peer p,String text)throws Exception{
        connect(p);send(5,text.getBytes(StandardCharsets.UTF_8));
        if(!"ready".equals(read(105)))throw new IOException();
    }
    String commit(boolean submit)throws Exception{
        socket.setSoTimeout(5000);send(4,(submit?"commit+return":"commit+only").getBytes(StandardCharsets.UTF_8));return read(104);
    }
    @Override public void close(){try{socket.close();}catch(IOException ignored){}}
}

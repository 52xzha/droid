package local.cactus.boot;

import java.io.*;
import java.nio.*;

final class Wave {
    private static void require(boolean valid) throws IOException {
        if(!valid)throw new IOException("Выберите WAV PCM 16 бит, моно или стерео, до 4 секунд.");
    }
    static byte[] read(InputStream input) throws IOException {
        byte[] raw=input.readNBytes(1048577);
        require(raw.length>=44 && raw.length<=1048576);
        ByteBuffer b=ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        require(b.getInt()==0x46464952 && b.getInt()==raw.length-8 && b.getInt()==0x45564157);
        int channels=0, hz=0;
        while(b.remaining()>=8){
            int tag=b.getInt(), n=b.getInt(), pos=b.position();
            require(n>=0 && n+(long)(n&1)<=b.remaining());
            if(tag==0x20746d66){
                require(n>=16 && b.getShort()==1);
                channels=b.getShort();hz=b.getInt();
                require((channels==1 || channels==2) && hz>=8000 && hz<=48000);
                require(b.getInt()==hz*channels*2 && b.getShort()==channels*2 && b.getShort()==16);
            }else if(tag==0x61746164){
                require(channels>0 && n>0 && n%(2*channels)==0 && n<=4*hz*channels*2);
                ByteBuffer out=ByteBuffer.allocate(44+n).order(ByteOrder.LITTLE_ENDIAN);
                out.putInt(0x46464952).putInt(n+36).putInt(0x45564157).putInt(0x20746d66).putInt(16);
                out.putShort((short)1).putShort((short)channels).putInt(hz).putInt(2*channels*hz);
                out.putShort((short)(2*channels)).putShort((short)16).putInt(tag).putInt(n);
                out.put(raw,pos,n);
                return out.array();
            }
            b.position(pos+n+(n&1));
        }
        throw new IOException("В WAV нет звуковой дорожки.");
    }
}

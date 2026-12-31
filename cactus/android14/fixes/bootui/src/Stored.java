package local.cactus.boot;
import java.io.*;
import java.util.zip.*;

final class Stored extends ZipOutputStream {
    Stored(File file) throws IOException {super(new BufferedOutputStream(new FileOutputStream(file)));}
    void addFile(String name,File file) throws IOException {
        CRC32 crc=new CRC32();
        byte[] buffer=new byte[32768];
        try(InputStream in=new FileInputStream(file)){
            for(int n;(n=in.read(buffer))!=-1;)crc.update(buffer,0,n);
        }
        ZipEntry entry=new ZipEntry(name);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(file.length());
        entry.setCompressedSize(file.length());
        entry.setCrc(crc.getValue());
        entry.setTime(1704067200000L);
        putNextEntry(entry);
        try(InputStream in=new FileInputStream(file)){in.transferTo(this);}
        closeEntry();
    }
    void add(String name, byte[] bytes) throws IOException {
        CRC32 crc=new CRC32();
        crc.update(bytes);
        ZipEntry entry=new ZipEntry(name);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(bytes.length);
        entry.setCompressedSize(bytes.length);
        entry.setCrc(crc.getValue());
        entry.setTime(1704067200000L);
        putNextEntry(entry);
        write(bytes);
        closeEntry();
    }
    void text(String name,String value) throws IOException {add(name,value.getBytes("UTF-8"));}
}

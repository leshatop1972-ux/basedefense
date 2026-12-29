package com.lesha_top1972.basedefense.studio;

import java.io.*;
import java.nio.file.*;

/** Big-endian frame count of quads followed by four (ARGB, x, z, y) vertices per quad. */
public final class QuadStream implements AutoCloseable {
    private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
    private final DataOutputStream frame=new DataOutputStream(bytes);
    private final DataOutputStream out;
    public QuadStream(Path path)throws IOException{
        out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)));
    }
    public void vertex(int argb,double x,double y,double z){
        try{
            frame.writeInt(argb);
            frame.writeFloat((float)x);
            frame.writeFloat((float)z);
            frame.writeFloat((float)y);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    public void flushFrame()throws IOException{
        if(bytes.size()%64!=0)throw new IOException("incomplete quad");
        out.writeInt(bytes.size()/64);
        bytes.writeTo(out);
        bytes.reset();
    }
    @Override public void close()throws IOException{out.close();}
}

package RESP;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class RespParser {
    
    public static List<String> parse(ByteBuffer buffer){
        List<String> result = new ArrayList<>();

        char prefix = (char) buffer.get();

        if (prefix == '+') {
            result.add(readSimple(buffer));
            return result;
        }

        if (prefix != '*') throw new RuntimeException("Invalid RESP: * or + expected");

        int arg = readArg(buffer);

        for (int i=0; i<arg; i++){
            if((char)buffer.get() != '$') throw new RuntimeException("Expected Bulk String");

            int size = readArg(buffer);
            byte[] data = new byte[size];
            buffer.get(data);
            result.add(new String(data));
            
            buffer.get();
            buffer.get();
        }
        return result;
    }

    public static List<String> parse(ByteBuffer buffer, boolean flag){
        List<String> result = new ArrayList<>();
        int bytes = 0;

        char prefix = (char) buffer.get();
        bytes++;

        if (prefix != '*') throw new RuntimeException("Invalid RESP: *");

        int[] arg = readArg(buffer, bytes);
        bytes = arg[1];

        for (int i=0; i<arg[0]; i++){
            if((char)buffer.get() != '$') throw new RuntimeException("Expected Bulk String");
            bytes++;

            int[] size = readArg(buffer, bytes);
            bytes = size[1];
            byte[] data = new byte[size[0]];
            buffer.get(data);
            bytes += data.length;
            result.add(new String(data));

            buffer.get();
            buffer.get();
            bytes += 2;
        }
        result.add(String.valueOf(bytes));
        return result;
    }

    public static int parseRDBHeader(ByteBuffer buffer) {
        if (buffer.get() != '$') throw new RuntimeException("Expected $");
        StringBuilder sb = new StringBuilder();

        while (true) {
            char c = (char) buffer.get();
            if (c=='\r'){
                buffer.get();
                break;
            }
            sb.append(c);
        }

        return Integer.parseInt(sb.toString());
    }

    public static int readArg(ByteBuffer buffer){
        StringBuilder sb = new StringBuilder();

        while (true) { 
            char c = (char) buffer.get();
            if (c=='\r'){
                buffer.get();
                break;
            }
            sb.append(c);
        }

        return Integer.parseInt(sb.toString());
    }

    public static int[] readArg(ByteBuffer buffer, int bytes){
        StringBuilder sb = new StringBuilder();
        int[] a = new int[2];

        while (true) {
            char c = (char) buffer.get();
            bytes++;
            if (c=='\r'){
                buffer.get();
                bytes++;
                break;
            }
            sb.append(c);
        }

        a[0] = Integer.parseInt(sb.toString());
        a[1] = bytes;
        return a;
    }

    public static String readSimple(ByteBuffer buffer) {
        StringBuilder sb = new StringBuilder();

        while (true) {
            char c = (char) buffer.get();
            if (c=='\r') {
                buffer.get();
                break;
            }
            sb.append(c);
        }
        return sb.toString();
    }
}


package server;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;

public class WaitingReplconfAck {
    public static SocketChannel client;
    public static int requiredReplicas;
    public static int targetOffset;
    public static int responded;
    public static long timeout = Long.MAX_VALUE;

    public WaitingReplconfAck(SocketChannel client, int requiredReplicas, int targetOffset, long timeout) {
        WaitingReplconfAck.client = client;
        WaitingReplconfAck.requiredReplicas = requiredReplicas;
        WaitingReplconfAck.targetOffset = targetOffset;
        WaitingReplconfAck.responded = responded;
        WaitingReplconfAck.timeout = timeout;
    }

    public static void add(String s) {
        if (Integer.parseInt(s) < targetOffset) return;
        responded++;
    }

    public static void check() throws IOException{
        if (System.currentTimeMillis() > timeout || responded >= requiredReplicas) write();
    }

    public static void write() throws IOException{
        if (client == null) return;
        String response = ":" + responded + "\r\n";
        client.write(ByteBuffer.wrap(response.getBytes()));

        timeout = Long.MAX_VALUE;
        responded = 0;
        client = null;
    }
}

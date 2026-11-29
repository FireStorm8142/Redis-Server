package Replication;

import RESP.RespEncoder;
import RESP.RespParser;
import server.Server;
import server.WaitingReplconfAck;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.List;

public class ReplicationMaster {

    private final Server server;
    private List<Replica> replicas = new ArrayList<>();

    public ReplicationMaster(Server server) {
        this.server = server;
    }

    public void processRequest(SelectionKey key, ByteBuffer buffer) throws IOException {
        Replica replica = (Replica) key.attachment();
        List<String> command;
        switch(replica.getState()) {
            case WAITING_FOR_REPLCONF:
                String ok = "+OK\r\n";
                replica.getChannel().write(ByteBuffer.wrap(ok.getBytes()));
                replica.setState(Replica.stateMaster.WAITING_FOR_CAPA);
                break;

            case WAITING_FOR_CAPA:
                command = RespParser.parse(buffer);
                if ("replconf".equalsIgnoreCase(command.getFirst())) {
                    String ok2 = "+OK\r\n";
                    replica.getChannel().write(ByteBuffer.wrap(ok2.getBytes()));
                    replica.setState(Replica.stateMaster.WAITING_FOR_PSYNC);
                }
                break;

            case WAITING_FOR_PSYNC:
                command = RespParser.parse(buffer);
                if ("psync".equalsIgnoreCase(command.getFirst())) {
                    String response = "+FULLRESYNC "+ server.master_replid + " 0\r\n";
                    replica.getChannel().write(ByteBuffer.wrap(response.getBytes()));
                    byte[] rdb = {
                            0x52, 0x45, 0x44, 0x49, 0x53,
                            0x30, 0x30, 0x31, 0x31,
                            (byte) 0xFF,
                            0, 0, 0, 0, 0, 0, 0, 0, 0
                    };
                    response = "$" + rdb.length + "\r\n";
                    replica.getChannel().write(ByteBuffer.wrap(response.getBytes()));
                    replica.getChannel().write(ByteBuffer.wrap(rdb));
                    replica.setState(Replica.stateMaster.CONNECTED);
                    replicas.add(replica);
                    System.out.println("Slave connected");
                }
                break;

            case CONNECTED:
                command = RespParser.parse(buffer);
                if ("replconf".equalsIgnoreCase(command.getFirst()) && "ack".equalsIgnoreCase(command.get(1))) waitResponse(command);
                break;

            default: break;
        }
    }

    public void propagateCommand(List<String> command) throws IOException{
        String response = RespEncoder.encode(command);
        server.setOffset(response.length());
        for (Replica replica : replicas) {
            SocketChannel slave = replica.getChannel();
            slave.write(ByteBuffer.wrap(response.getBytes()));
        }
    }

    private void waitResponse(List<String> command) throws IOException{
        WaitingReplconfAck.add(command.get(2));
        WaitingReplconfAck.check();
    }

    public List<Replica> getReplicas() { return replicas; }

    public int replicasConnected() { return replicas.size(); }
}

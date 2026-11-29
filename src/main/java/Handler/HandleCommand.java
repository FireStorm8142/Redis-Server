package Handler;

import Replication.Replica;
import Replication.ReplicationMaster;
import server.*;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.SocketChannel;
import java.util.*;

public class HandleCommand {

    public static String handleCommand(List<String> command, SelectionKey key, SocketChannel clientChannel, ReplicationMaster replicationMaster) throws IOException {
        String cmd = command.getFirst().toUpperCase();
        String offset;
        if (key.attachment() != null && key.attachment().equals("master")) offset = command.removeLast();
        else offset = "0";
        String response = null;
        StringBuilder sb;
        boolean master = replicationMaster != null;
        switch(cmd) {
            //This case is a temporary handler for redis-cli, it expects the server send a bulk string,
            //else the cli sits in a loop doing nothing.
            case "COMMAND":
                response = "*0\r\n";
                break;

            case "ECHO":
                String msg = command.size() > 1 ? command.get(1) : "";
                response = "$"+msg.length()+"\r\n"+msg+"\r\n";
                break;

            case "PING":
                if ("master".equals(key.attachment())) break;
                response = "+PONG\r\n";
                break;

            case "GET":
                long now = System.currentTimeMillis();
                if (Server.getInstance().getExpiry().getOrDefault(command.get(1), Long.MAX_VALUE) < now) {
                    Server.getInstance().getExpiry().remove(command.get(1));
                    Server.getInstance().getStorage().remove(command.get(1));
                }
                String value = Server.getInstance().getStorage().getOrDefault(command.get(1), null);
                if (value != null) {
                    response = "$"+value.length()+"\r\n"+value+"\r\n";
                } else {
                    response = "$-1\r\n";
                }
                break;

            case "SET":
                if (command.size() > 3) {
                    if (command.get(3).equalsIgnoreCase("PX")) {
                        Server.getInstance().getExpiry().put(command.get(1), System.currentTimeMillis() + Long.parseLong(command.get(4)));
                    } else {
                        Server.getInstance().getExpiry().put(command.get(1), System.currentTimeMillis() + Long.parseLong(command.get(4)) * 1000);
                    }
                }
                Server.getInstance().getStorage().put(command.get(1), command.get(2));
                response = "+OK\r\n";
                if (master) replicationMaster.propagateCommand(command);
                break;

            case "RPUSH":
                boolean served = false;
                List<String> list = Server.getInstance().getListStorage().getOrDefault(command.get(1), null);
                Queue<WaitingClients> queue = Server.getInstance().getWaitingClients().getOrDefault(command.get(1), null);
                while (queue != null && !queue.isEmpty()) {
                    WaitingClients wc = queue.poll();
                    if (wc.expiry > System.currentTimeMillis()) {
                        String key1 = command.get(1);
                        String value1 = command.get(2);
                        response = "*2\r\n"+"$"+key1.length()+"\r\n"+key1+"\r\n"+"$"+value1.length()+"\r\n"+value1+"\r\n";
                        wc.client.write(ByteBuffer.wrap(response.getBytes()));
                        if (list == null) list = new ArrayList<>();
                        for (int i = 3; i < command.size(); i++) {
                            list.add(command.get(i));
                        }
                        Server.getInstance().getListStorage().put(command.get(1), list);
                        int size = list.size() + 1;
                        response = ":"+size+"\r\n";
                        served = true;
                        break;
                    }
                }
                if (!served) {
                    if (list == null) list = new ArrayList<>();
                    for (int i = 2; i < command.size(); i++) {
                        list.add(command.get(i));
                    }
                    Server.getInstance().getListStorage().put(command.get(1), list);

                    int size = list.size();
                    response = ":" + size + "\r\n";
                }
                break;

            case "LRANGE":
                List<String> array = Server.getInstance().getListStorage().getOrDefault(command.get(1), null);
                if (array == null) response = "*0\r\n";
                else {
                    int start=Integer.parseInt(command.get(2));
                    start = Math.max((start >= 0 ? start : array.size()+start), 0);
                    int end=Integer.parseInt(command.get(3));
                    end = Math.min((end >= 0 ? end : array.size()+end), array.size()-1);
                    if (start > end){
                        response = "*0\r\n";
                        break;
                    }
                    List<String> temp = array.subList(start, end+1);
                    sb = new StringBuilder();
                    sb.append("*").append(temp.size()).append("\r\n");
                    for (String s : temp) {
                        sb.append("$").append(s.length()).append("\r\n").append(s).append("\r\n");
                    }
                    response=sb.toString();
                }
                break;

            case "LPUSH":
                List<String> list2 = Server.getInstance().getListStorage().getOrDefault(command.get(1), null);
                if (list2 == null) list2 = new ArrayList<>();
                for (int i = 2; i<command.size(); i++){
                    list2.addFirst(command.get(i));
                }
                Server.getInstance().getListStorage().put(command.get(1), list2);
                response = ":"+list2.size()+"\r\n";
                break;

            case "LLEN":
                List<String> list3 = Server.getInstance().getListStorage().getOrDefault(command.get(1), null);
                if (list3 == null) response = ":0\r\n";
                else response = ":"+list3.size()+"\r\n";
                break;

            case "LPOP":
                List<String> list4  = Server.getInstance().getListStorage().getOrDefault(command.get(1), null);
                if (list4 == null) response = "$-1\r\n";
                else{
                    if (command.size() > 2){
                        int temp = Integer.parseInt(command.get(2));
                        sb = new StringBuilder();

                        sb.append("*").append(Math.min(temp, list4.size())).append("\r\n");
                        if (temp >= list4.size()){
                            while(!list4.isEmpty()){
                                String element = list4.removeFirst();
                                sb.append("$").append(element.length()).append("\r\n").append(element).append("\r\n");
                            }
                            response = sb.toString();
                            break;
                        }

                        while (temp > 0){
                            String element = list4.removeFirst();
                            sb.append("$").append(element.length()).append("\r\n").append(element).append("\r\n");
                            temp--;
                        }
                        response = sb.toString();
                        break;
                    }

                    String element = list4.removeFirst();
                    response="$"+element.length()+"\r\n"+element+"\r\n";
                }
                break;

            case "BLPOP":
                List<String> list5 = Server.getInstance().getListStorage().getOrDefault(command.get(1), null);

                if (list5 == null || list5.isEmpty()) {
                    Queue<WaitingClients> queue1 = Server.getInstance().getWaitingClients().get(command.get(1));
                    if (queue1 == null) {
                        queue1 = new ArrayDeque<>();
                        Server.getInstance().getWaitingClients().put(command.get(1), queue1);
                    }
                    double timeout = Double.parseDouble(command.get(2));
                    queue1.add(new WaitingClients(clientChannel, timeout));
                }
                else{
                    String element = list5.removeFirst();
                    int size1 = element.length();
                    response = "*2\r\n"+"$" + command.get(1).length() + "\r\n" + command.get(1) + "\r\n"+"$" + size1 + "\r\n" + element + "\r\n";
                    break;
                }
                break;

            case "INFO":
                if (command.get(1).equalsIgnoreCase("Replication")) response = "$" + Server.getInstance().getReplInfo().length() + "\r\n" + Server.getInstance().getReplInfo() + "\r\n";
                break;

            case "CONFIG":
                if (command.get(2).equalsIgnoreCase("dir")) response = "*2\r\n$3\r\ndir\r\n$" + Server.getInstance().dir.length() + "\r\n" + Server.getInstance().dir + "\r\n";
                else if (command.get(2).equalsIgnoreCase("dbfilename")) response = "*2\r\n$10\r\ndbfilename\r\n$" + Server.getInstance().dbfilename.length() + "\r\n" + Server.getInstance().dbfilename + "\r\n";
                break;

            case "KEYS":
                sb = new StringBuilder();
                if ("*".equals(command.get(1))) {
                    Set<String> keys = Server.getInstance().getStorage().keySet();
                    sb.append("*").append(keys.size()).append("\r\n");
                    for (String key1 : keys) {
                        sb.append("$").append(key1.length()).append("\r\n").append(key1).append("\r\n");
                    }
                }
                response = sb.toString();
                break;

//---------------PUB/SUB SECTION---------------//

            case "SUBSCRIBE":
                Set<SocketChannel> subscribers = Server.getInstance().getSubscribers().computeIfAbsent(command.get(1), _ -> new HashSet<>());
                subscribers.add(clientChannel);
                Set<String> subscriptions = Server.getInstance().getSubscriptions().computeIfAbsent(clientChannel, _ -> new HashSet<>());
                subscriptions.add(command.get(1));
                key.attach("subscribed");
                response = "*3\r\n$9\r\nsubscribe\r\n$" + command.get(1).length() + "\r\n" + command.get(1) + "\r\n:" + subscriptions.size() + "\r\n";
                break;

            case "PUBLISH":
                response = HandleSubscribed.handlePubSub(command, key, clientChannel);
                break;

//---------------REPLICATION SECTION---------------//

            case "REPLCONF":
                response = "*3\r\n$8\r\nREPLCONF\r\n$3\r\nACK\r\n$" + String.valueOf(Server.getInstance().getOffset()).length() + "\r\n" + Server.getInstance().getOffset() + "\r\n";
                clientChannel.write(ByteBuffer.wrap(response.getBytes()));
                break;

            case "WAIT":
                int replicasNum = Integer.parseInt(command.get(1));
                long timeout = System.currentTimeMillis() + Long.parseLong(command.get(2));
                if (replicationMaster == null) break;
                if (Server.getInstance().getOffset() == 0) {
                    response = ":" + replicationMaster.replicasConnected() + "\r\n";
                    break;
                }
                new WaitingReplconfAck(clientChannel, replicasNum, Server.getInstance().getOffset(), timeout);
                String getAck = "*3\r\n$8\r\nREPLCONF\r\n$6\r\nGETACK\r\n$1\r\n*\r\n";
                for (Replica replica : replicationMaster.getReplicas()) {
                    SocketChannel channel = replica.getChannel();
                    channel.write(ByteBuffer.wrap(getAck.getBytes()));
                }
                break;

            default:
                break;
        }
        Server.getInstance().setOffset(Integer.parseInt(offset));
        return response;
    }
}

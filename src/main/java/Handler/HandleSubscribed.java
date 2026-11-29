package Handler;

import server.Server;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.SocketChannel;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class HandleSubscribed {

    public static String handlePubSub(List<String> command, SelectionKey key, SocketChannel clientChannel) throws IOException {
        String cmd = command.getFirst().toUpperCase();
        String response = null;
        switch (cmd) {

            case "SUBSCRIBE":
                {Set<SocketChannel> subscribers = Server.getInstance().getSubscribers().computeIfAbsent(command.get(1), _ -> new HashSet<>());
                subscribers.add(clientChannel);}
                Set<String> subscriptions = Server.getInstance().getSubscriptions().computeIfAbsent(clientChannel, _ -> new HashSet<>());
                subscriptions.add(command.get(1));
                response = "*3\r\n$9\r\nsubscribe\r\n$" + command.get(1).length() + "\r\n" + command.get(1) + "\r\n:" + subscriptions.size() + "\r\n";
                break;

            case "PSUBSCRIBE":
                break;

            case "UNSUBSCRIBE":
                Set<String> subscribedChannels = Server.getInstance().getSubscriptions().get(clientChannel);
                subscribedChannels.remove(command.get(1));
                Server.getInstance().getSubscribers().get(command.get(1)).remove(clientChannel);
                response = "*3\r\n$11\r\nunsubscribe\r\n$" + command.get(1).length() + "\r\n" + command.get(1) + "\r\n:" + subscribedChannels.size() + "\r\n";
                break;

            case "PUNSUBSCRIBE":
                break;

            case "PING":
                response = "*2\r\n$4\r\npong\r\n$0\r\n\r\n";
                break;

            case "PUBLISH":
                if ("subscribed".equals(key.attachment())) {
                    response = "-ERR Can't execute '" + command.getFirst() + "': only (P|S)SUBSCRIBE / (P|S)UNSUBSCRIBE / PING / QUIT / RESET are allowed in this context\r\n";
                    break;
                }
                Set<SocketChannel> subscribers = Server.getInstance().getSubscribers().get(command.get(1));
                String responseToSubscribers = "*3\r\n$7\r\nmessage\r\n$" + command.get(1).length() + "\r\n" + command.get(1) + "\r\n$" + command.get(2).length() + "\r\n" + command.get(2) + "\r\n";
                for (SocketChannel subscriber : subscribers) subscriber.write(ByteBuffer.wrap(responseToSubscribers.getBytes()));
                response = ":" + subscribers.size() + "\r\n";
                break;

            default: response = "-ERR Can't execute '" + command.getFirst() + "': only (P|S)SUBSCRIBE / (P|S)UNSUBSCRIBE / PING / QUIT / RESET are allowed in this context\r\n";
        }

        return response;
    }
}

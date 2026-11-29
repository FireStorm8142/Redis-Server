package server;

import java.nio.channels.SocketChannel;
import java.util.HashMap;
import java.util.List;
import java.util.Queue;
import java.util.Set;

public class Server {
    private static Server server;
    public String role;
    public int port;
    public String dir;
    public String dbfilename;
    public String master_replid;
    public int master_repl_offset;
    public String master_host;
    public int master_port;
    public HashMap<String, String> storage;
    public HashMap<String, Long> expiry;
    public HashMap<String, List<String>> listStorage;
    public HashMap<String, Queue<WaitingClients>> waitingClients;
    public HashMap<String, Set<SocketChannel>> subscribers;
    public HashMap<SocketChannel, Set<String>> subscriptions;


    public Server(String role, int port, String dir, String dbfilename, String master_replid, int master_repl_offset, String master_host, int master_port){
        this.role = role;
        this.port = port;
        this.dir = dir;
        this.dbfilename = dbfilename;
        this.master_replid = master_replid;
        this.master_repl_offset = master_repl_offset;
        this.master_host = master_host;
        this.master_port = master_port;
        this.storage = new HashMap<>();
        this.expiry = new HashMap<>();
        this.listStorage = new HashMap<>();
        this.waitingClients = new HashMap<>();
        this.subscribers = new HashMap<>();
        this.subscriptions = new HashMap<>();
        server = this;
    }

    public String getReplInfo(){
        return  "role:" + role + "\r\n" +
                "master_replid:" + master_replid + "\r\n" +
                "master_repl_offset:" + master_repl_offset + "\r\n" +
                "master_host:" + master_host + "\r\n" +
                "master_port:" + master_port + "\r\n";
    }

    public static Server getInstance() { return server; }

    public HashMap<String, String> getStorage() { return storage; }

    public HashMap<String, Long> getExpiry() { return expiry; }

    public HashMap<String, List<String>> getListStorage() { return listStorage; }

    public HashMap<String, Queue<WaitingClients>> getWaitingClients() { return waitingClients; }

    public HashMap<String, Set<SocketChannel>> getSubscribers() { return subscribers; }

    public HashMap<SocketChannel, Set<String>> getSubscriptions() { return subscriptions; }

    public int getOffset() { return master_repl_offset; }

    public void setOffset(int offset) { master_repl_offset += offset; }

}

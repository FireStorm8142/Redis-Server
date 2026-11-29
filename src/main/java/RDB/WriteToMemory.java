package RDB;

import server.Server;

public class WriteToMemory {

    public static void writeKeyValue(String key, String value) {
        Server.getInstance().getStorage().put(key, value);
        Server.getInstance().getExpiry().remove(key);
    }

    public static void writeKeyValue(String key, String value, int expiry) {
        Server.getInstance().getExpiry().put(key, expiry * 1000L);
        Server.getInstance().getStorage().put(key, value);
    }

    public static void writeKeyValue(String key, String value, long expiry) {
        Server.getInstance().getExpiry().put(key, expiry);
        Server.getInstance().getStorage().put(key, value);
    }
}
